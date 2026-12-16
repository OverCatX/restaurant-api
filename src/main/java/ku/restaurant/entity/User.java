package ku.restaurant.entity;

import jakarta.persistence.*;
import ku.restaurant.security.AttributeEncryptor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_info")
public class User {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(unique = true)
    private String username;
    private String password;

    // Lab 7: column-level encryption - name is encrypted in the database
    @Convert(converter = AttributeEncryptor.class)
    private String name;
    private String role;

    // Lab 9: which identity provider created this account (LOCAL or GOOGLE)
    private String provider;
    private Instant createdAt;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
