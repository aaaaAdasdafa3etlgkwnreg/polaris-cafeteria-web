package com.epiis.app.business;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.epiis.app.dataaccess.EmpleadoRepository;
import com.epiis.app.dto.DtoEmpleado;
import com.epiis.app.entity.Empleado;

@Service
public class EmpleadoBusiness {

    private final EmpleadoRepository empleadoRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    @Autowired
    public EmpleadoBusiness(EmpleadoRepository empleadoRepository, BCryptPasswordEncoder passwordEncoder) {
        this.empleadoRepository = empleadoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean insert(DtoEmpleado dto) {
        if (dto == null || dto.getNombre() == null || dto.getNombre().trim().isEmpty()) {
            throw new IllegalArgumentException("El nombre del empleado es requerido");
        }
        if (dto.getPassword() == null || dto.getPassword().trim().isEmpty()) {
            throw new IllegalArgumentException("La contraseña del empleado es requerida");
        }

        String nombreLimpio = dto.getNombre().trim();
        if (empleadoRepository.existsByNombre(nombreLimpio)) {
            throw new IllegalArgumentException("Ya existe un empleado registrado con el nombre: " + dto.getNombre());
        }

        Empleado empleado = new Empleado();
        empleado.setIdEmpleado(
                dto.getIdEmpleado() != null && !dto.getIdEmpleado().trim().isEmpty()
                        ? dto.getIdEmpleado().trim()
                        : UUID.randomUUID().toString()
        );
        empleado.setNombre(nombreLimpio);
        empleado.setPassword(passwordEncoder.encode(dto.getPassword()));

        String rolUpper = dto.getRol() != null ? dto.getRol().trim().toUpperCase() : "EMPLEADO";
        if (!"SUPERADMIN".equals(rolUpper) && !"EMPLEADO".equals(rolUpper)) {
            rolUpper = "EMPLEADO";
        }
        empleado.setRol(rolUpper);
        empleado.setEstado(dto.getEstado() != null ? dto.getEstado() : true);

        Timestamp ahora = new Timestamp(new Date().getTime());
        empleado.setCreatedAt(ahora);
        empleado.setUpdatedAt(ahora);

        empleadoRepository.save(empleado);
        return true;
    }

    public List<DtoEmpleado> getAll() {
        List<Empleado> empleados = empleadoRepository.findAll();
        List<DtoEmpleado> dtos = new ArrayList<>();

        for (Empleado e : empleados) {
            DtoEmpleado dto = new DtoEmpleado();
            dto.setIdEmpleado(e.getIdEmpleado());
            dto.setNombre(e.getNombre());
            dto.setRol(e.getRol() != null ? e.getRol() : "EMPLEADO");
            dto.setEstado(e.getEstado() != null ? e.getEstado() : true);
            if (e.getCreatedAt() != null) {
                dto.setCreatedAt(new Date(e.getCreatedAt().getTime()));
            }
            if (e.getUpdatedAt() != null) {
                dto.setUpdatedAt(new Date(e.getUpdatedAt().getTime()));
            }
            dtos.add(dto);
        }

        return dtos;
    }

    /**
     * Valida credenciales soportando hashes BCrypt y registros legados en texto plano.
     */
    public boolean verifyPassword(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        if (isBcryptHash(storedPassword)) {
            return passwordEncoder.matches(rawPassword, storedPassword);
        }
        return storedPassword.equals(rawPassword);
    }

    public String encodePassword(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    private boolean isBcryptHash(String value) {
        return value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$");
    }
}
