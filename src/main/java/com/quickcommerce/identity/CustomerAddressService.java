package com.quickcommerce.identity;

import com.quickcommerce.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CustomerAddressService {
    private final CustomerAddressRepository addresses;

    public CustomerAddressService(CustomerAddressRepository addresses) {
        this.addresses = addresses;
    }

    @Transactional(readOnly = true)
    public List<CustomerAddress> list(String customerId) {
        return addresses.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    @Transactional
    public CustomerAddress create(String customerId, AddressRequest request) {
        boolean makeDefault = addresses.findByCustomerIdOrderByCreatedAtDesc(customerId).isEmpty();
        return addresses.save(new CustomerAddress(customerId, request, makeDefault));
    }

    @Transactional
    public CustomerAddress update(String customerId, String id, AddressRequest request) {
        CustomerAddress address = owned(customerId, id);
        address.update(request);
        return addresses.save(address);
    }

    @Transactional
    public void delete(String customerId, String id) {
        CustomerAddress address = owned(customerId, id);
        addresses.delete(address);
        if (address.isDefaultAddress()) {
            addresses.findByCustomerIdOrderByCreatedAtDesc(customerId).stream().findFirst()
                    .ifPresent(next -> {
                        next.setDefaultAddress(true);
                        addresses.save(next);
                    });
        }
    }

    @Transactional
    public CustomerAddress setDefault(String customerId, String id) {
        List<CustomerAddress> customerAddresses = addresses.findWithLockingByCustomerId(customerId);
        CustomerAddress selected = customerAddresses.stream().filter(item -> item.getId().equals(id))
                .findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Address not found"));
        customerAddresses.forEach(item -> item.setDefaultAddress(item.getId().equals(id)));
        return addresses.save(selected);
    }

    private CustomerAddress owned(String customerId, String id) {
        return addresses.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Address not found"));
    }
}
