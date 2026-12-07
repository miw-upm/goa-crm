package es.upm.api.domain.ports.out.user;

import es.upm.api.domain.model.external.UserSnapshot;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserFinder {
    List<UserSnapshot> findCustomers(String mobile);
    UserSnapshot readCustomer(UUID id);
    Optional<UserSnapshot> customerByMobile(String mobile);
    UserSnapshot readAssignableEmployee(String mobile);
    UserSnapshot readEmployee(String mobile);
}
