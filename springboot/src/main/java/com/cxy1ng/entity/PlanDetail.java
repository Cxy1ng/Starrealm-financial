package com.cxy1ng.entity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 存钱计划明细实体（支持关联真实账单快照与共攒存入人追溯）
 */
public class PlanDetail implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private BigDecimal money;
    private BigDecimal sum;
    private String date;
    private Integer planId;
    private Integer billId;
    private Integer contributorUserId;
    private String billType;
    private String billCategory;
    private String billPayee;
    private String billDetail;
    private Date billTime;
    private String billPayment;
    private Date deletedAt;

    /** 展示字段：存入人用户名 */
    private String contributorUsername;
    /** 展示字段：存入人昵称 */
    private String contributorName;
    /** 展示字段：存入人头像 */
    private String contributorAvatar;

    /** 查询筛选字段：关键词、开始日期、结束日期 */
    private String keyword;
    private String start;
    private String end;

    public BigDecimal getSum() {
        return sum;
    }

    public void setSum(BigDecimal sum) {
        this.sum = sum;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public BigDecimal getMoney() {
        return money;
    }

    public void setMoney(BigDecimal money) {
        this.money = money;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public Integer getPlanId() {
        return planId;
    }

    public void setPlanId(Integer planId) {
        this.planId = planId;
    }

    public Integer getBillId() {
        return billId;
    }

    public void setBillId(Integer billId) {
        this.billId = billId;
    }

    public Integer getContributorUserId() {
        return contributorUserId;
    }

    public void setContributorUserId(Integer contributorUserId) {
        this.contributorUserId = contributorUserId;
    }

    public String getBillType() {
        return billType;
    }

    public void setBillType(String billType) {
        this.billType = billType;
    }

    public String getBillCategory() {
        return billCategory;
    }

    public void setBillCategory(String billCategory) {
        this.billCategory = billCategory;
    }

    public String getBillPayee() {
        return billPayee;
    }

    public void setBillPayee(String billPayee) {
        this.billPayee = billPayee;
    }

    public String getBillDetail() {
        return billDetail;
    }

    public void setBillDetail(String billDetail) {
        this.billDetail = billDetail;
    }

    public Date getBillTime() {
        return billTime;
    }

    public void setBillTime(Date billTime) {
        this.billTime = billTime;
    }

    public String getBillPayment() {
        return billPayment;
    }

    public void setBillPayment(String billPayment) {
        this.billPayment = billPayment;
    }

    public Date getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Date deletedAt) {
        this.deletedAt = deletedAt;
    }

    public String getContributorUsername() {
        return contributorUsername;
    }

    public void setContributorUsername(String contributorUsername) {
        this.contributorUsername = contributorUsername;
    }

    public String getContributorName() {
        return contributorName;
    }

    public void setContributorName(String contributorName) {
        this.contributorName = contributorName;
    }

    public String getContributorAvatar() {
        return contributorAvatar;
    }

    public void setContributorAvatar(String contributorAvatar) {
        this.contributorAvatar = contributorAvatar;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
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
}
