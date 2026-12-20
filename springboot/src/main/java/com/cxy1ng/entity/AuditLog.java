package com.cxy1ng.entity;

import java.io.Serializable;
import java.util.Date;

/**
 * 全站操作审计与冷静期撤回快照实体（「陶片放逐」核心实体）
 */
public class AuditLog implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String operatorType;
    private Integer operatorId;
    private String operatorName;
    private String targetUserType;
    private Integer targetUserId;
    private String targetUserName;
    private String module;
    private String action;
    private Integer targetId;
    private String targetIds;
    private String summary;
    private String reason;
    private String beforeSnapshot;
    private String afterSnapshot;
    private String clientIp;
    private Integer reversible;
    private String rollbackStatus;
    private Date userRollbackDeadline;
    private Date adminRollbackDeadline;
    private String rolledBackBy;
    private Date rolledBackTime;
    private Date createTime;

    /** 非持久化：列表筛查关键词 */
    private String keyword;

    /** 非持久化：后端计算当前登录角色是否可立即撤回该条记录 */
    private Boolean canRollback;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getOperatorType() {
        return operatorType;
    }

    public void setOperatorType(String operatorType) {
        this.operatorType = operatorType;
    }

    public Integer getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Integer operatorId) {
        this.operatorId = operatorId;
    }

    public String getOperatorName() {
        return operatorName;
    }

    public void setOperatorName(String operatorName) {
        this.operatorName = operatorName;
    }

    public String getTargetUserType() {
        return targetUserType;
    }

    public void setTargetUserType(String targetUserType) {
        this.targetUserType = targetUserType;
    }

    public Integer getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(Integer targetUserId) {
        this.targetUserId = targetUserId;
    }

    public String getTargetUserName() {
        return targetUserName;
    }

    public void setTargetUserName(String targetUserName) {
        this.targetUserName = targetUserName;
    }

    public String getModule() {
        return module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public Integer getTargetId() {
        return targetId;
    }

    public void setTargetId(Integer targetId) {
        this.targetId = targetId;
    }

    public String getTargetIds() {
        return targetIds;
    }

    public void setTargetIds(String targetIds) {
        this.targetIds = targetIds;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getBeforeSnapshot() {
        return beforeSnapshot;
    }

    public void setBeforeSnapshot(String beforeSnapshot) {
        this.beforeSnapshot = beforeSnapshot;
    }

    public String getAfterSnapshot() {
        return afterSnapshot;
    }

    public void setAfterSnapshot(String afterSnapshot) {
        this.afterSnapshot = afterSnapshot;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public Integer getReversible() {
        return reversible;
    }

    public void setReversible(Integer reversible) {
        this.reversible = reversible;
    }

    public String getRollbackStatus() {
        return rollbackStatus;
    }

    public void setRollbackStatus(String rollbackStatus) {
        this.rollbackStatus = rollbackStatus;
    }

    public Date getUserRollbackDeadline() {
        return userRollbackDeadline;
    }

    public void setUserRollbackDeadline(Date userRollbackDeadline) {
        this.userRollbackDeadline = userRollbackDeadline;
    }

    public Date getAdminRollbackDeadline() {
        return adminRollbackDeadline;
    }

    public void setAdminRollbackDeadline(Date adminRollbackDeadline) {
        this.adminRollbackDeadline = adminRollbackDeadline;
    }

    public String getRolledBackBy() {
        return rolledBackBy;
    }

    public void setRolledBackBy(String rolledBackBy) {
        this.rolledBackBy = rolledBackBy;
    }

    public Date getRolledBackTime() {
        return rolledBackTime;
    }

    public void setRolledBackTime(Date rolledBackTime) {
        this.rolledBackTime = rolledBackTime;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Boolean getCanRollback() {
        return canRollback;
    }

    public void setCanRollback(Boolean canRollback) {
        this.canRollback = canRollback;
    }
}
