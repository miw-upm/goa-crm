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
        return users.find(fragment, "CUSTOMER", true);
    }

    @Override
    public List<UserSnapshot> readByIds(List<UUID> ids) {
        return ids.isEmpty() ? List.of() : users.readByIds(ids);
    }

    @Override
    public UserSnapshot readById(UUID id) {
        return users.read(id.toString());
    }

    @Override
    public List<UUID> findIds(String client) {
        return findCustomers(client).stream().map(UserSnapshot::getId).toList();
    }

    @Override
    public UserSnapshot readCustomer(UUID id) {
        UserSnapshot user = users.read(id.toString());
        if (!"CUSTOMER".equals(user.getRole())) {
            throw new BadRequestException("Seleccione un cliente.");
        }
        return requireActiveCustomer(user);
    }

    private UserSnapshot requireActiveCustomer(UserSnapshot user) {
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new BadRequestException("El cliente está inactivo.");
        }
        return user;
    }

    @Override
    public Optional<UserSnapshot> customerByMobile(String mobile) {
        try {
            UserSnapshot user = users.read(mobile);
            return Optional.of(user).filter(u -> "CUSTOMER".equals(u.getRole())).map(this::requireActiveCustomer);
        } catch (FeignException.NotFound exception) {
            return Optional.empty();
        }
    }

    @Override
    public UserSnapshot readEmployee(String mobile, List<String> roles) {
        UserSnapshot user;
        try {
            user = users.read(mobile);
        } catch (FeignException.NotFound exception) {
            throw new BadRequestException("No se ha encontrado al empleado.");
        }
        if (!Boolean.TRUE.equals(user.getActive()) || !roles.contains(user.getRole())) {
            throw new BadRequestException("El responsable debe ser un empleado activo.");
        }
        return user;
    }
}
