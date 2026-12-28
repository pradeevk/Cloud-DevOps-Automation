package com.devops.platform.dto.response;

import com.devops.platform.enums.Role;
import java.util.Set;

public record UserResponse(
        String id,
        String name,
        String email,
        Set<Role> roles
) {
}