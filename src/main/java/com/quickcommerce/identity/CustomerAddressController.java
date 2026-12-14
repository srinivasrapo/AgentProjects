package com.quickcommerce.identity;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/addresses")
public class CustomerAddressController {
    private final CustomerAddressService addresses;

    public CustomerAddressController(CustomerAddressService addresses) {
        this.addresses = addresses;
    }

    @GetMapping
    public List<CustomerAddress> list(Authentication authentication) {
        return addresses.list(authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerAddress create(Authentication authentication, @Valid @RequestBody AddressRequest request) {
        return addresses.create(authentication.getName(), request);
    }

    @PutMapping("/{id}")
    public CustomerAddress update(Authentication authentication, @PathVariable String id,
                                  @Valid @RequestBody AddressRequest request) {
        return addresses.update(authentication.getName(), id, request);
    }

    @PutMapping("/{id}/default")
    public CustomerAddress setDefault(Authentication authentication, @PathVariable String id) {
        return addresses.setDefault(authentication.getName(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication authentication, @PathVariable String id) {
        addresses.delete(authentication.getName(), id);
    }
}
