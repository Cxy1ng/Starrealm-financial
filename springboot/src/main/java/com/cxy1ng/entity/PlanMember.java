package com.cxy1ng.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 多人共攒存钱计划成员实体
 */
public class PlanMember implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String ROLE_OWNER = "OWNER";
    public static final String ROLE_COLLABORATOR = "COLLABORATOR";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_LEFT = "LEFT";
    public static final String STATUS_REMOVED = "REMOVED";

    private Integer id;
    private Integer planId;
    private Integer userId;
    private String role;
    private String status;
    private Date joinedAt;
    private Date createTime;
    private Date updateTime;

    /** 展示字段：成员用户名 */
    private String username;
    /** 展示字段：成员昵称 */
    private String name;
    /** 展示字段：成员头像 */
    private String avatar;
    /** 统计字段：累计净存入金额 */
    private BigDecimal contributedAmount;
    /** 统计字段：累计明细笔数 */
    private Integer contributionCount;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getPlanId() {
        return planId;
    }

    public void setPlanId(Integer planId) {
        this.planId = planId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Date getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(Date joinedAt) {
        this.joinedAt = joinedAt;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }

    public Date getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime) {
        this.updateTime = updateTime;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public BigDecimal getContributedAmount() {
        return contributedAmount;
    }

    public void setContributedAmount(BigDecimal contributedAmount) {
        this.contributedAmount = contributedAmount;
    }

    public Integer getContributionCount() {
        return contributionCount;
    }

    public void setContributionCount(Integer contributionCount) {
        this.contributionCount = contributionCount;
    }
}
