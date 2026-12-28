package com.devops.platform.service;

import com.devops.platform.dto.response.UserResponse;

public interface UserService {

    UserResponse getCurrentUser(String email);
}