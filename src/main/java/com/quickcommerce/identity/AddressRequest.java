package com.quickcommerce.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Size(max = 50) String label,
        @NotBlank @Size(max = 300) String line1,
        @Size(max = 300) String line2,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 20) @Pattern(regexp = "[A-Za-z0-9 -]+") String postalCode,
        @NotBlank @Size(max = 20) @Pattern(regexp = "[+0-9 ()-]{7,20}") String contactPhone) {
}
