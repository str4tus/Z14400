package oit.is.team8.z14400.model;

import java.time.LocalDateTime;

public class GroupActivityLog {

  private Long id;
  private Long groupId;
  private LocalDateTime operatedAt;
  private String operatorName;
  private String actionType;
  private String targetType;
  private String targetIdentifier;
  private String targetDisplayName;
  private String beforeValue;
  private String afterValue;
  private String detailsJson;

  public GroupActivityLog() {
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getGroupId() {
    return groupId;
  }

  public void setGroupId(Long groupId) {
    this.groupId = groupId;
  }

  public LocalDateTime getOperatedAt() {
    return operatedAt;
  }

  public void setOperatedAt(LocalDateTime operatedAt) {
    this.operatedAt = operatedAt;
  }

  public String getOperatorName() {
    return operatorName;
  }

  public void setOperatorName(String operatorName) {
    this.operatorName = operatorName;
  }

  public String getActionType() {
    return actionType;
  }

  public void setActionType(String actionType) {
    this.actionType = actionType;
  }

  public String getTargetType() {
    return targetType;
  }

  public void setTargetType(String targetType) {
    this.targetType = targetType;
  }

  public String getTargetIdentifier() {
    return targetIdentifier;
  }

  public void setTargetIdentifier(String targetIdentifier) {
    this.targetIdentifier = targetIdentifier;
  }

  public String getTargetDisplayName() {
    return targetDisplayName;
  }

  public void setTargetDisplayName(String targetDisplayName) {
    this.targetDisplayName = targetDisplayName;
  }

  public String getBeforeValue() {
    return beforeValue;
  }

  public void setBeforeValue(String beforeValue) {
    this.beforeValue = beforeValue;
  }

  public String getAfterValue() {
    return afterValue;
  }

  public void setAfterValue(String afterValue) {
    this.afterValue = afterValue;
  }

  public String getDetailsJson() {
    return detailsJson;
  }

  public void setDetailsJson(String detailsJson) {
    this.detailsJson = detailsJson;
  }
}
