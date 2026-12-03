package com.suizo.ps4.enrollmentnode.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;

import static org.apache.commons.lang3.Validate.*;

@Entity
@SQLRestriction("archived = false")
public class Admin {

    @Id
    @Column(name = "admin_id")
    private int adminId;

    private String firstname;
    private String lastname;

    @Column(nullable = false)
    private boolean archived = false;

    public Admin(int adminId, String firstname, String lastname) {
        isTrue(adminId >= 0, "adminId must be non-negative, was: " + adminId);
        notBlank(firstname);
        notBlank(lastname);

        this.adminId = adminId;
        this.firstname = firstname;
        this.lastname = lastname;
    }

    public void archive() {
        validState(!archived, "admin %d is already archived", adminId);
        this.archived = true;
    }

    public int getAdminId() {
        return adminId;
    }
    public String getFirstname() {
        return firstname;
    }
    public String getLastname() {
        return lastname;
    }
    public boolean isArchived() { return archived; }

    @Override
    public String toString() {
        return "Admin#" + adminId + " " + firstname + " " + lastname;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + adminId;
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        Admin other = (Admin) obj;
        return adminId == other.adminId;
    }

	/** For JPA-Hibernate only! Do not call! */
	protected Admin() {
		this.adminId = -1;
		this.firstname = null;
		this.lastname = null;
	}




}
