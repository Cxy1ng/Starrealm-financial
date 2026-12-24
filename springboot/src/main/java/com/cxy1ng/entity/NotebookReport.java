package com.cxy1ng.entity;

import java.io.Serializable;
import java.util.Date;

/**
 * 记账日记举报工单实体
 */
public class NotebookReport implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer notebookId;
    private Integer reporterId;
    private String reasonTags;
    private String reasonDetail;
    private String status;
    private Date createTime;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getNotebookId() {
        return notebookId;
    }

    public void setNotebookId(Integer notebookId) {
        this.notebookId = notebookId;
    }

    public Integer getReporterId() {
        return reporterId;
    }

    public void setReporterId(Integer reporterId) {
        this.reporterId = reporterId;
    }

    public String getReasonTags() {
        return reasonTags;
    }

    public void setReasonTags(String reasonTags) {
        this.reasonTags = reasonTags;
    }

    public String getReasonDetail() {
        return reasonDetail;
    }

    public void setReasonDetail(String reasonDetail) {
        this.reasonDetail = reasonDetail;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }
}
