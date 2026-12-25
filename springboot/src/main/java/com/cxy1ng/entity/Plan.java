package com.cxy1ng.entity;

import java.io.Serializable;
import java.math.BigDecimal;

public class Plan implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String name;
    private String cover;
    private BigDecimal money;
    private String start;
    private String end;
    private Integer userId;
    private String date;

    private Integer percent;

    private String status;

    private String userName;
    private Integer isHidden;
    private String hideReason;
    private String hiddenBy;
    private java.util.Date hiddenTime;
    private Integer republishCount;
    private java.util.Date deletedAt;
    private String deletedBy;
    private String deleteReason;

    /** 计划模式(SOLO-个人独攒 / SHARED-多人共攒，切换为共攒后不可退回) */
    private String planMode;
    /** 多人共攒邀请码 */
    private String inviteCode;
    /** 共攒成员人数上限 */
    private Integer maxMembers;
    /** 共攒加入方式(APPROVAL-需发起人审批 / DIRECT-凭码直加) */
    private String joinPolicy;

    /** 查询参数：包含本人发起或已加入的共攒计划 */
    private Integer participantUserId;
    /** 统计展示：累计净存入金额 */
    private BigDecimal savedAmount;
    /** 统计展示：有效明细笔数 */
    private Integer detailCount;
    /** 统计展示：共攒活跃成员数 */
    private Integer memberCount;
    /** 展示字段：当前用户在该计划中的角色(OWNER/COLLABORATOR) */
    private String currentUserRole;

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getPercent() {
        return percent;
    }

    public void setPercent(Integer percent) {
        this.percent = percent;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCover() {
        return cover;
    }

    public void setCover(String cover) {
        this.cover = cover;
    }

    public BigDecimal getMoney() {
        return money;
    }

    public void setMoney(BigDecimal money) {
        this.money = money;
    }

    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return end;
    }

    public void setEnd(String end) {
        this.end = end;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public Integer getIsHidden() {
        return isHidden;
    }

    public void setIsHidden(Integer isHidden) {
        this.isHidden = isHidden;
    }

    public String getHideReason() {
        return hideReason;
    }

    public void setHideReason(String hideReason) {
        this.hideReason = hideReason;
    }

    public String getHiddenBy() {
        return hiddenBy;
    }

    public void setHiddenBy(String hiddenBy) {
        this.hiddenBy = hiddenBy;
    }

    public java.util.Date getHiddenTime() {
        return hiddenTime;
    }

    public void setHiddenTime(java.util.Date hiddenTime) {
        this.hiddenTime = hiddenTime;
    }

    public Integer getRepublishCount() {
        return republishCount;
    }

    public void setRepublishCount(Integer republishCount) {
        this.republishCount = republishCount;
    }

    public java.util.Date getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(java.util.Date deletedAt) {
        this.deletedAt = deletedAt;
    }

    public String getDeletedBy() {
        return deletedBy;
    }

    public void setDeletedBy(String deletedBy) {
        this.deletedBy = deletedBy;
    }

    public String getDeleteReason() {
        return deleteReason;
    }

    public void setDeleteReason(String deleteReason) {
        this.deleteReason = deleteReason;
    }

    public String getPlanMode() {
        return planMode;
    }

    public void setPlanMode(String planMode) {
        this.planMode = planMode;
    }

    public String getInviteCode() {
        return inviteCode;
    }

    public void setInviteCode(String inviteCode) {
        this.inviteCode = inviteCode;
    }

    public Integer getMaxMembers() {
        return maxMembers;
    }

    public void setMaxMembers(Integer maxMembers) {
        this.maxMembers = maxMembers;
    }

    public String getJoinPolicy() {
        return joinPolicy;
    }

    public void setJoinPolicy(String joinPolicy) {
        this.joinPolicy = joinPolicy;
    }

    public Integer getParticipantUserId() {
        return participantUserId;
    }

    public void setParticipantUserId(Integer participantUserId) {
        this.participantUserId = participantUserId;
    }

    public BigDecimal getSavedAmount() {
        return savedAmount;
    }

    public void setSavedAmount(BigDecimal savedAmount) {
        this.savedAmount = savedAmount;
    }

    public Integer getDetailCount() {
        return detailCount;
    }

    public void setDetailCount(Integer detailCount) {
        this.detailCount = detailCount;
    }

    public Integer getMemberCount() {
        return memberCount;
    }

    public void setMemberCount(Integer memberCount) {
        this.memberCount = memberCount;
    }

    public String getCurrentUserRole() {
        return currentUserRole;
    }

    public void setCurrentUserRole(String currentUserRole) {
        this.currentUserRole = currentUserRole;
    }

}
