package com.agroenvios.clientes.primary.service;

import com.agroenvios.clientes.primary.dto.fiscal.DatosFiscalesRequest;
import com.agroenvios.clientes.primary.dto.fiscal.DatosFiscalesResponse;
import com.agroenvios.clientes.primary.model.DatosFiscales;
import com.agroenvios.clientes.primary.model.RegimenFiscal;
import com.agroenvios.clientes.primary.model.User;
import com.agroenvios.clientes.primary.repository.DatosFiscalesRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DatosFiscalesService {

    private final DatosFiscalesRepository datosFiscalesRepository;

    public Optional<DatosFiscalesResponse> obtener(User user) {
        return datosFiscalesRepository.findByUserId(user.getId()).map(DatosFiscalesResponse::from);
    }

    public Optional<DatosFiscales> buscar(Long userId) {
        return datosFiscalesRepository.findByUserId(userId);
    }

    /** Crea o reemplaza los datos fiscales del usuario, validando RFC y régimen contra el tipo de persona. */
    public DatosFiscalesResponse guardar(User user, DatosFiscalesRequest request) {
        String rfc = request.getRfc().trim().toUpperCase(Locale.ROOT);
        if (!request.getTipoPersona().rfcValido(rfc)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, request.getTipoPersona().mensajeRfc()
                    + " con el formato del SAT");
        }
        RegimenFiscal regimen = RegimenFiscal.porClave(request.getRegimenFiscal())
                .filter(r -> r.aplicaA(request.getTipoPersona()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "El régimen fiscal no corresponde al tipo de persona"));

        DatosFiscales datos = datosFiscalesRepository.findByUserId(user.getId()).orElseGet(() -> {
            DatosFiscales nuevo = new DatosFiscales();
            nuevo.setUser(user);
            return nuevo;
        });
        datos.setRfc(rfc);
        // El SAT lo compara contra la constancia: mayúsculas y sin espacios repetidos.
        datos.setNombreFiscal(request.getNombreFiscal().trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT));
        datos.setTipoPersona(request.getTipoPersona());
        datos.setCodigoPostal(request.getCodigoPostal());
        datos.setCorreo(request.getCorreo().trim());
        datos.setRegimenFiscal(regimen.clave());
        try {
            datosFiscalesRepository.save(datos);
        } catch (DataIntegrityViolationException e) {
            // Dos guardados en paralelo del mismo usuario: el otro ya creó la fila.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tus datos fiscales se están guardando, intenta de nuevo");
        }
        log.info("Datos fiscales guardados para el usuario {}", user.getId());
        return DatosFiscalesResponse.from(datos);
    }
}
