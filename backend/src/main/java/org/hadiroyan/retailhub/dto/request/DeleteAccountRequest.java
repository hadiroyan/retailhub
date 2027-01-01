package org.hadiroyan.retailhub.dto.request;

import jakarta.validation.constraints.NotBlank;

public class DeleteAccountRequest {

    @NotBlank(message = "Password is required")
    public String password;
}
