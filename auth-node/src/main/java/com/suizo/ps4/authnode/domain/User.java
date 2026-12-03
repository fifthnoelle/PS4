package com.suizo.ps4.authnode.domain;

import jakarta.persistence.*;
import static org.apache.commons.lang3.Validate.*;
import java.util.Objects;

@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_users_role_ref", columnNames = {"role", "reference_id"})
        }
)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "reference_id")
    private Integer referenceId;

    // JPA requirement
    protected User() {}

    public User(String username, String passwordHash, Role role, Integer referenceId) {
        notBlank(username, "Username cannot be blank");
        notBlank(passwordHash, "Password hash cannot be blank");
        notNull(role, "Role cannot be null");

        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.referenceId = referenceId;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public Integer getReferenceId() { return referenceId; }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User user)) return false;
        return Objects.equals(username, user.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(username);
    }
}
