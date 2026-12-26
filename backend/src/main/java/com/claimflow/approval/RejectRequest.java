package com.claimflow.approval;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// a rejection must explain itself, or the employee can't fix the claim
public record RejectRequest(@NotBlank @Size(max = 500) String comment) {}