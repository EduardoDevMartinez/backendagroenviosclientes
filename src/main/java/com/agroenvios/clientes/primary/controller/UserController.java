package com.agroenvios.clientes.primary.controller;

import com.agroenvios.clientes.primary.dto.fiscal.DatosFiscalesRequest;
import com.agroenvios.clientes.primary.dto.fiscal.DatosFiscalesResponse;
import com.agroenvios.clientes.primary.dto.user.PushTokenRequest;
import com.agroenvios.clientes.primary.dto.user.ResponseUser;
import com.agroenvios.clientes.primary.model.User;
import com.agroenvios.clientes.primary.service.DatosFiscalesService;
import com.agroenvios.clientes.primary.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final DatosFiscalesService datosFiscalesService;

    private User getCurrentAuthUser() {
        return (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    // 204 cuando el cliente aún no registra sus datos fiscales: la app abre el formulario.
    @GetMapping("/datos-fiscales")
    public ResponseEntity<DatosFiscalesResponse> getDatosFiscales() {
        return datosFiscalesService.obtener(getCurrentAuthUser())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/datos-fiscales")
    public ResponseEntity<DatosFiscalesResponse> saveDatosFiscales(@RequestBody @Valid DatosFiscalesRequest request) {
        return ResponseEntity.ok(datosFiscalesService.guardar(getCurrentAuthUser(), request));
    }

    @GetMapping("/me")
    public ResponseEntity<ResponseUser> getCurrentUserData() {
        return ResponseEntity.ok(userService.getCurrentUser());
    }

    @PutMapping("/update")
    public ResponseEntity<ResponseUser> updateUser(
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String paterno,
            @RequestParam(required = false) String materno,
            @RequestParam(required = false) String telefono,
            @RequestParam(name = "file", required = false) MultipartFile file
    ) {
        return ResponseEntity.ok(userService.updateUser(nombre, paterno, materno, telefono, file));
    }

    @PostMapping("/push-token")
    public ResponseEntity<Void> savePushToken(@RequestBody @Valid PushTokenRequest request) {
        userService.savePushToken(request.getToken());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/push-token")
    public ResponseEntity<Void> deletePushToken() {
        userService.deletePushToken();
        return ResponseEntity.ok().build();
    }

    @PostMapping("/phone/request-code")
    public ResponseEntity<String> requestPhoneCode() {
        return userService.requestPhoneCode();
    }

    @PostMapping("/phone/verify")
    public ResponseEntity<String> verifyPhone(@RequestParam String code) {
        return userService.verifyPhone(code);
    }
}
