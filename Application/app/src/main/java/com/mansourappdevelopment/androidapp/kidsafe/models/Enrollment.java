package com.mansourappdevelopment.androidapp.kidsafe.models;

public class Enrollment {
	private String code;
	private String parentUid;
	private String parentEmail;
	private String status;
	private long createdAt;
	private long claimedAt;
	private String childUid;
	private String childEmail;

	public Enrollment() {
	}

	public Enrollment(String code, String parentUid, String parentEmail, String status, long createdAt) {
		this.code = code;
		this.parentUid = parentUid;
		this.parentEmail = parentEmail;
		this.status = status;
		this.createdAt = createdAt;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getParentUid() {
		return parentUid;
	}

	public void setParentUid(String parentUid) {
		this.parentUid = parentUid;
	}

	public String getParentEmail() {
		return parentEmail;
	}

	public void setParentEmail(String parentEmail) {
		this.parentEmail = parentEmail;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public long getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(long createdAt) {
		this.createdAt = createdAt;
	}

	public long getClaimedAt() {
		return claimedAt;
	}

	public void setClaimedAt(long claimedAt) {
		this.claimedAt = claimedAt;
	}

	public String getChildUid() {
		return childUid;
	}

	public void setChildUid(String childUid) {
		this.childUid = childUid;
	}

	public String getChildEmail() {
		return childEmail;
	}

	public void setChildEmail(String childEmail) {
		this.childEmail = childEmail;
	}
}
