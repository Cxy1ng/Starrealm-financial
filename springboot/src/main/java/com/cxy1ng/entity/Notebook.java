package com.cxy1ng.entity;

import java.io.Serializable;

public class Notebook implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String title;
    private String cover;
    private String content;
    private Integer userId;
    private String date;
    private String userName;
    private Integer isHidden;
    private String hideReason;
    private String hiddenBy;
    private java.util.Date hiddenTime;
    private Integer republishCount;
    private java.util.Date deletedAt;
    private String deletedBy;
    private String deleteReason;

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCover() {
        return cover;
    }

    public void setCover(String cover) {
        this.cover = cover;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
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

}
