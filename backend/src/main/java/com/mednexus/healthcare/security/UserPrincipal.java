package com.mednexus.healthcare.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.*;

public class UserPrincipal implements UserDetails {

    private final UUID userId;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final UUID hospitalId;
    private final UUID patientId;
    private final boolean active;
    private final Set<String> roles;
    private final Set<String> permissions;
    private final Collection<? extends GrantedAuthority> authorities;

    public UserPrincipal(
            UUID userId,
            String email,
            String fullName,
            String passwordHash,
            UUID hospitalId,
            UUID patientId,
            boolean active,
            Set<String> roles,
            Set<String> permissions
    ) {
        this.userId = userId;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.hospitalId = hospitalId;
        this.patientId = patientId;
        this.active = active;
        this.roles = Collections.unmodifiableSet(roles);
        this.permissions = Collections.unmodifiableSet(permissions);

        List<GrantedAuthority> auths = new ArrayList<>();
        roles.forEach(r -> auths.add(new SimpleGrantedAuthority("ROLE_" + r)));
        permissions.forEach(p -> auths.add(new SimpleGrantedAuthority(p)));
        this.authorities = Collections.unmodifiableList(auths);
    }

    public UUID getUserId() { return userId; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public UUID getHospitalId() { return hospitalId; }
    public UUID getPatientId() { return patientId; }
    public Set<String> getRoles() { return roles; }
    public Set<String> getPermissions() { return permissions; }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() { return authorities; }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return email; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return active; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return active; }
}
