package com.epiis.app.business;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.epiis.app.JwtService;
import com.epiis.app.dataaccess.EmpleadoRepository;
import com.epiis.app.dto.LoginRequest;
import com.epiis.app.dto.LoginResponse;
import com.epiis.app.entity.Empleado;

@Service
public class AuthService {

    private final EmpleadoRepository empleadoRepository;
    private final JwtService jwtService;
    private final BCryptPasswordEncoder passwordEncoder;

    @Autowired
    public AuthService(EmpleadoRepository empleadoRepository,
                       JwtService jwtService,
                       BCryptPasswordEncoder passwordEncoder) {
        this.empleadoRepository = empleadoRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Autentica un empleado y genera un token JWT.
     */
    public LoginResponse login(LoginRequest request) {
        if (request.getNombre() == null || request.getNombre().trim().isEmpty()) {
            return crearRespuestaError("El nombre de usuario es requerido");
        }

        if (request.getPassword() == null || request.getPassword().isEmpty()) {
            return crearRespuestaError("La contraseña es requerida");
        }

        Empleado empleado = empleadoRepository.findByNombre(request.getNombre().trim());
        if (empleado == null) {
            return crearRespuestaError("Usuario no encontrado");
        }

        if (!Boolean.TRUE.equals(empleado.getEstado())) {
            return crearRespuestaError("Usuario inactivo");
        }

        if (!passwordMatches(request.getPassword(), empleado.getPassword())) {
            return crearRespuestaError("Contraseña incorrecta");
        }

        String rol = empleado.getRol() != null ? empleado.getRol() : "EMPLEADO";
        String token = jwtService.generateToken(
                empleado.getIdEmpleado(),
                empleado.getNombre(),
                rol
        );

        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setIdEmpleado(empleado.getIdEmpleado());
        response.setNombre(empleado.getNombre());
        response.setRol(rol);
        response.setEstado(empleado.getEstado());
        response.setMensaje("Login exitoso");

        return response;
    }

    /**
     * Valida un token y retorna los datos del empleado.
     */
    public LoginResponse validateToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return crearRespuestaError("Token no proporcionado");
        }

        if (!jwtService.isTokenValid(token)) {
            return crearRespuestaError("Token inválido");
        }

        if (jwtService.isTokenExpired(token)) {
            return crearRespuestaError("Token expirado");
        }

        String idEmpleado = jwtService.getIdEmpleadoFromToken(token);
        Empleado empleado = empleadoRepository.findById(idEmpleado).orElse(null);

        if (empleado == null) {
            return crearRespuestaError("Empleado no encontrado");
        }

        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setIdEmpleado(empleado.getIdEmpleado());
        response.setNombre(empleado.getNombre());
        response.setRol(empleado.getRol());
        response.setEstado(empleado.getEstado());
        response.setMensaje("Token válido");

        return response;
    }

    private boolean passwordMatches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        if (storedPassword.startsWith("$2a$") || storedPassword.startsWith("$2b$") || storedPassword.startsWith("$2y$")) {
            return passwordEncoder.matches(rawPassword, storedPassword);
        }
        return storedPassword.equals(rawPassword);
    }

    private LoginResponse crearRespuestaError(String mensaje) {
        LoginResponse response = new LoginResponse();
        response.setToken(null);
        response.setMensaje(mensaje);
        return response;
    }
}
