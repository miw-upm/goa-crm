package es.upm.api.adapter.out.user.feign;

import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.user.UserFinder;
import es.upm.miw.exception.BadRequestException;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UserFinderAdapter implements UserFinder {
    private final GoaUserClient users;

    @Override
    public List<UserSnapshot> findCustomers(String fragment) {
        // The user search includes staff for privileged callers and omits role in its summary.
        return users.find(fragment).stream()
                .filter(user -> user.mobile() != null && user.mobile().contains(fragment))
                .map(user -> users.read(user.id().toString()))
                .filter(user -> "CUSTOMER".equals(user.role()))
                .map(GoaUserClient.User::snapshot)
                .toList();
    }

    @Override
    public UserSnapshot readCustomer(UUID id) {
        GoaUserClient.User user = users.read(id.toString());
        if (!"CUSTOMER".equals(user.role())) {
            throw new BadRequestException("Seleccione un cliente.");
        }
        return user.snapshot();
    }

    @Override
    public Optional<UserSnapshot> customerByMobile(String mobile) {
        try {
            GoaUserClient.User user = users.read(mobile);
            return Optional.of(user).filter(u -> "CUSTOMER".equals(u.role())).map(GoaUserClient.User::snapshot);
        } catch (FeignException.NotFound exception) {
            return Optional.empty();
        }
    }

    @Override
    public UserSnapshot readEmployee(String mobile) {
        return readEmployee(mobile, List.of("ADMIN", "MANAGER", "LAWYER", "OPERATOR"));
    }

    @Override
    public UserSnapshot readAssignableEmployee(String mobile) {
        return readEmployee(mobile, List.of("MANAGER", "LAWYER", "OPERATOR"));
    }

    private UserSnapshot readEmployee(String mobile, List<String> roles) {
        GoaUserClient.User user;
        try {
            user = users.read(mobile);
        } catch (FeignException.NotFound exception) {
            throw new BadRequestException("No se ha encontrado al empleado.");
        }
        if (!Boolean.TRUE.equals(user.active()) || !roles.contains(user.role())) {
            throw new BadRequestException("El responsable debe ser un empleado activo.");
        }
        return user.snapshot();
    }
}
