package com.cxy1ng.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.cxy1ng.entity.*;
import com.cxy1ng.mapper.*;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;

/**
 * 冷静期到期永久物理销毁定时任务
 * <p>
 * 1. 超过 7 天未通过登录自动取消的主动注销账号 -> 物理清理头像、博客图片与全部关联数据；
 * 2. 超过 30 天冷静期未被超管回滚的软删除记录（账单、计划及明细、博客、账号） -> 物理清除并在销毁博客时同步释放磁盘图片。
 */
@Component
public class DataPurgeScheduler {

    private static final Logger log = LoggerFactory.getLogger(DataPurgeScheduler.class);

    @Resource
    private UserMapper userMapper;
    @Resource
    private AdminMapper adminMapper;
    @Resource
    private BillMapper billMapper;
    @Resource
    private PlanMapper planMapper;
    @Resource
    private PlanDetailMapper planDetailMapper;
    @Resource
    private PlanMemberMapper planMemberMapper;
    @Resource
    private BlogMapper blogMapper;
    @Resource
    private BlogInteractionMapper blogInteractionMapper;
    @Resource
    private AuditLogMapper auditLogMapper;
    @Resource
    private AuditLogService auditLogService;
    @Resource
    private SiteConfigService siteConfigService;
    @Resource
    private LoginSessionMapper loginSessionMapper;

    /**
     * 每天凌晨 03:00 执行冷静期到期清理
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void scheduledPurge() {
        purgeExpiredData(new Date());
    }

    /**
     * 执行所有到期冷静期数据物理销毁（支持定时调用及单元测试直调）
     */
    public void purgeExpiredData(Date now) {
        if (now == null) now = new Date();
        Date thirtyDaysAgo = new Date(now.getTime() - AuditLogService.ADMIN_COOLDOWN_MILLIS);

        // 1. 到期的主动注销账号（7天冷静期结束）
        List<User> expiredDeregisters = userMapper.selectExpiredDeregisterUsers(now);
        if (expiredDeregisters != null) {
            for (User u : expiredDeregisters) {
                try {
                    purgeUserCompletely(u);
                    auditLogService.record(null, "USER", u.getId(), u.getUsername(), "USER",
                            "DEREGISTER_PURGED", u.getId(), null,
                            "用户主动注销超过 7 天冷静期，系统自动永久注销并清理资源", null, null, null, false);
                } catch (Exception e) {
                    log.warn("清理到期注销用户 {} 失败: {}", u.getId(), e.getMessage());
                }
            }
        }

        // 2. 超过 30 天冷静期的管理员删号记录
        List<User> expiredUsers = userMapper.selectExpiredDeletedUsers(thirtyDaysAgo);
        if (expiredUsers != null) {
            for (User u : expiredUsers) {
                try {
                    purgeUserCompletely(u);
                } catch (Exception e) {
                    log.warn("物理清理超期用户 {} 失败: {}", u.getId(), e.getMessage());
                }
            }
        }

        // 3. 超过 30 天冷静期的管理员物理清除
        List<Admin> expiredAdmins = adminMapper.selectExpiredDeletedAdmins(thirtyDaysAgo);
        if (expiredAdmins != null) {
            for (Admin a : expiredAdmins) {
                try {
                    deleteAvatarFile(a.getAvatar());
                    adminMapper.physicalDeleteById(a.getId());
                } catch (Exception e) {
                    log.warn("物理清理超期管理员 {} 失败: {}", a.getId(), e.getMessage());
                }
            }
        }

        // 4. 超过 30 天冷静期的博客（此时才释放本地富文本插图、封面与背景图，保障冷静期内回滚不破图）
        List<Blog> expiredBlogs = blogMapper.selectExpiredDeleted(thirtyDaysAgo);
        if (expiredBlogs != null) {
            for (Blog item : expiredBlogs) {
                UserService.cleanupHtmlImages(item.getContent());
                deleteAvatarFile(item.getCover());
                deleteAvatarFile(item.getBanner());
                if (blogInteractionMapper != null) {
                    blogInteractionMapper.deleteReactionsByBlogId(item.getId());
                    blogInteractionMapper.deleteFavoritesByBlogId(item.getId());
                    blogInteractionMapper.deleteReportsByBlogId(item.getId());
                }
                blogMapper.physicalDeleteById(item.getId());
            }
        }

        // 5. 超过 30 天冷静期的存钱计划及明细
        List<Plan> expiredPlans = planMapper.selectExpiredDeleted(thirtyDaysAgo);
        if (expiredPlans != null) {
            for (Plan p : expiredPlans) {
                planDetailMapper.physicalDeleteByPlanId(p.getId());
                if (planMemberMapper != null) {
                    planMemberMapper.deleteByPlanId(p.getId());
                }
                deleteAvatarFile(p.getCover());
                planMapper.physicalDeleteById(p.getId());
            }
        }
        List<PlanDetail> expiredDetails = planDetailMapper.selectExpiredDeleted(thirtyDaysAgo);
        if (expiredDetails != null) {
            for (PlanDetail pd : expiredDetails) {
                planDetailMapper.physicalDeleteById(pd.getId());
            }
        }

        // 6. 超过 30 天冷静期的账单
        List<Bill> expiredBills = billMapper.selectExpiredDeleted(thirtyDaysAgo);
        if (expiredBills != null) {
            for (Bill b : expiredBills) {
                billMapper.physicalDeleteById(b.getId());
            }
        }

        // 7. 标记超期审计日志为已过期不可撤回
        auditLogMapper.markExpiredPurged(now);

        // 8. 标记超时未清理会话为过期，并删除 30 天之前的历史登录记录
        if (loginSessionMapper != null) {
            loginSessionMapper.markExpiredSessions(now);
            loginSessionMapper.deleteHistoryOlderThan(thirtyDaysAgo);
        }
    }

    private void purgeUserCompletely(User dbUser) {
        if (dbUser == null || dbUser.getId() == null) return;
        Integer userId = dbUser.getId();
        deleteAvatarFile(dbUser.getAvatar());

        Blog queryBlog = new Blog();
        queryBlog.setUserId(userId);
        List<Blog> blogList = blogMapper.selectAll(queryBlog);
        if (blogList != null) {
            for (Blog item : blogList) {
                UserService.cleanupHtmlImages(item.getContent());
                deleteAvatarFile(item.getCover());
                deleteAvatarFile(item.getBanner());
                if (blogInteractionMapper != null) {
                    blogInteractionMapper.deleteReactionsByBlogId(item.getId());
                    blogInteractionMapper.deleteFavoritesByBlogId(item.getId());
                    blogInteractionMapper.deleteReportsByBlogId(item.getId());
                }
                blogMapper.physicalDeleteById(item.getId());
            }
        }

        Bill queryBill = new Bill();
        queryBill.setUserId(userId);
        List<Bill> billList = billMapper.selectAll(queryBill);
        if (billList != null) {
            for (Bill b : billList) {
                billMapper.physicalDeleteById(b.getId());
            }
        }

        Plan queryPlan = new Plan();
        queryPlan.setUserId(userId);
        List<Plan> planList = planMapper.selectAll(queryPlan);
        if (planList != null) {
            for (Plan p : planList) {
                planDetailMapper.physicalDeleteByPlanId(p.getId());
                if (planMemberMapper != null) {
                    planMemberMapper.deleteByPlanId(p.getId());
                }
                deleteAvatarFile(p.getCover());
                planMapper.physicalDeleteById(p.getId());
            }
        }
        if (planMemberMapper != null) {
            planMemberMapper.deleteByUserId(userId);
        }

        try {
            siteConfigService.putSystemValue("user_need_change_pwd_" + userId, "0", "用户已彻底注销", "system");
        } catch (Exception ignored) {}

        userMapper.physicalDeleteById(userId);
    }

    private void deleteAvatarFile(String fileUrl) {
        if (StrUtil.isNotBlank(fileUrl) && fileUrl.contains("/files/")) {
            String fileName = fileUrl.substring(fileUrl.lastIndexOf("/files/") + 7);
            String filePath = System.getProperty("user.dir") + "/files/" + fileName;
            try {
                FileUtil.del(filePath);
            } catch (Exception ignored) {}
        }
    }
}
