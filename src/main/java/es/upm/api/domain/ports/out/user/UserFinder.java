package es.upm.api.domain.ports.out.user;

import es.upm.api.domain.model.external.UserSnapshot;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserFinder {
    List<UserSnapshot> findCustomers(String mobile);

    List<UserSnapshot> readByIds(List<UUID> ids);

    UserSnapshot readById(UUID id);

    List<UUID> findIds(String client);

    UserSnapshot readCustomer(UUID id);

    Optional<UserSnapshot> customerByMobile(String mobile);

    UserSnapshot readEmployee(String mobile, List<String> roles);

    default UserSnapshot readEmployee(String mobile) {
        return readEmployee(mobile, List.of("ADMIN", "MANAGER", "LAWYER", "OPERATOR"));
    }
}
