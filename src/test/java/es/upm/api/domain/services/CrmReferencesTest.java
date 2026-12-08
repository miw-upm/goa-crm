package es.upm.api.domain.services;

import es.upm.api.domain.model.PhoneCall;
import es.upm.api.domain.model.external.UserSnapshot;
import es.upm.api.domain.ports.out.user.UserFinder;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class CrmReferencesTest {
    @Test
    void resolvesThirtyDistinctUsersInOneBatch() {
        var users = mock(UserFinder.class);
        var references = new CrmReferences(users, null);
        var ids = IntStream.range(0, 30).mapToObj(i -> UUID.randomUUID()).toList();
        var customers = ids.stream().map(id -> UserSnapshot.builder().id(id).firstName("Ana").build()).toList();
        var calls = ids.stream().map(id -> {
            var reference = UserSnapshot.builder().id(id).build();
            return PhoneCall.builder().customer(reference).handledBy(reference).build();
        }).toList();
        when(users.readByIds(ids)).thenReturn(customers);

        assertThat(references.resolveCalls(calls)).extracting(PhoneCall::getCustomer)
                .containsExactlyElementsOf(customers);
        verify(users).readByIds(ids);
        verifyNoMoreInteractions(users);
    }
}
