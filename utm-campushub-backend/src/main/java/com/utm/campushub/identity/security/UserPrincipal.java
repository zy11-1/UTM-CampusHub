package com.utm.campushub.identity.security;

import com.utm.campushub.identity.user.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String matricNo;
    private final String password;
    private final String role;
    private final Long clubId;
    private final boolean active;

    public UserPrincipal(User user) {
        this.id = user.getId();
        this.matricNo = user.getMatricNo();
        this.password = user.getPasswordHash();
        this.role = user.getRole();
        this.clubId = user.getClubId();
        this.active = "ACTIVE".equalsIgnoreCase(user.getStatus());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getUsername() {
        return matricNo;
    }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return active; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return active; }
}
