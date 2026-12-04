package com.claimflow.user;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
// "user" is a reserved word in PostgreSQL so the table is users"
@Table (name="users")
@Getter
// JPA needs a no-arg constructor; protected stops other code from creating half-built objects
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    // matches GENERATED ALWAYS AS IDENTITY : the database assigns the id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String email;

    // Spring Boot maps camelCase fields to snake_case columns automatically (passwordHash -> password_hash)
    @Setter
    private String passwordHash;

    @Setter
    private String fullName;

    //stores "EMPLOYEE" as text. Never use ORDINAL: it stores 0,1,2 and breaks if you reorder the enum
    @Setter
    @Enumerated(EnumType.STRING)
    private Role role;

    // `LAZY: don't load the manager row unless someone actually calls getManager()
    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private User manager;

    @Setter
    private boolean enabled = true;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    public User(String email, String passwordHash, String fullName, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
    }
}

