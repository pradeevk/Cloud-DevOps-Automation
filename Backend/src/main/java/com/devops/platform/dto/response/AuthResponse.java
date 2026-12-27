
package com.devops.platform.dto.response;

import com.devops.platform.enums.Role;

import java.util.Set;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        String email,
        String name,
        Set<Role> roles
) {
}
