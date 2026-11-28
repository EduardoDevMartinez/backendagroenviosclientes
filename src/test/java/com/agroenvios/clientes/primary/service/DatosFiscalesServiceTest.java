package com.agroenvios.clientes.primary.service;

import com.agroenvios.clientes.primary.dto.fiscal.DatosFiscalesRequest;
import com.agroenvios.clientes.primary.dto.fiscal.DatosFiscalesResponse;
import com.agroenvios.clientes.primary.model.DatosFiscales;
import com.agroenvios.clientes.primary.model.TipoPersona;
import com.agroenvios.clientes.primary.model.User;
import com.agroenvios.clientes.primary.repository.DatosFiscalesRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** El RFC y el régimen fiscal tienen que corresponder al tipo de persona antes de guardarse. */
class DatosFiscalesServiceTest {

    private final DatosFiscalesRepository repository = mock(DatosFiscalesRepository.class);
    private final DatosFiscalesService service = new DatosFiscalesService(repository);
    private final User user = new User();

    private DatosFiscalesRequest request(TipoPersona tipo, String rfc, String regimen) {
        DatosFiscalesRequest r = new DatosFiscalesRequest();
        r.setTipoPersona(tipo);
        r.setRfc(rfc);
        r.setNombreFiscal("  juan   pérez lópez ");
        r.setRegimenFiscal(regimen);
        r.setCodigoPostal("20000");
        r.setCorreo("cliente@correo.com");
        return r;
    }

    @Test
    void guardaPersonaFisicaNormalizandoElRfc() {
        user.setId(5L);
        when(repository.findByUserId(5L)).thenReturn(Optional.empty());

        DatosFiscalesResponse res = service.guardar(user, request(TipoPersona.FISICA, " xaxx010101000 ", "612"));

        assertEquals("XAXX010101000", res.rfc());
        assertEquals("JUAN PÉREZ LÓPEZ", res.nombreFiscal());
        assertEquals("612", res.regimenFiscal());
        verify(repository).save(any(DatosFiscales.class));
    }

    @Test
    void rechazaRfcDePersonaMoralComoFisica() {
        assertThrows(ResponseStatusException.class,
                () -> service.guardar(user, request(TipoPersona.FISICA, "ABC010101AB1", "612")));
        verify(repository, never()).save(any());
    }

    @Test
    void rechazaRegimenQueNoAplicaAlTipoDePersona() {
        // 601 es solo de personas morales
        assertThrows(ResponseStatusException.class,
                () -> service.guardar(user, request(TipoPersona.FISICA, "XAXX010101000", "601")));
        // 605 es solo de personas físicas
        assertThrows(ResponseStatusException.class,
                () -> service.guardar(user, request(TipoPersona.MORAL, "ABC010101AB1", "605")));
        verify(repository, never()).save(any());
    }

    @Test
    void aceptaRegimenCompartidoPorAmbosTipos() {
        user.setId(6L);
        when(repository.findByUserId(6L)).thenReturn(Optional.empty());

        assertEquals("626", service.guardar(user, request(TipoPersona.MORAL, "ABC010101AB1", "626")).regimenFiscal());
    }
}
