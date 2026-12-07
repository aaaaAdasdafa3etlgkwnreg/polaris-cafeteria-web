package com.epiis.app.business;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.sql.Timestamp;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.epiis.app.dataaccess.EmpleadoRepository;
import com.epiis.app.dto.DtoEmpleado;
import com.epiis.app.entity.Empleado;

@ExtendWith(MockitoExtension.class)
class EmpleadoBusinessTest {

    @Mock
    private EmpleadoRepository empleadoRepository;

    private BCryptPasswordEncoder passwordEncoder;
    private EmpleadoBusiness empleadoBusiness;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        empleadoBusiness = new EmpleadoBusiness(empleadoRepository, passwordEncoder);
    }

    @Test
    void insertDebeEncriptarPasswordConBCryptYValidarLogin() {
        when(empleadoRepository.existsByNombre("Carlos")).thenReturn(false);

        DtoEmpleado dto = new DtoEmpleado();
        dto.setNombre("Carlos");
        dto.setPassword("claveSegura123");
        dto.setRol("EMPLEADO");

        boolean resultado = empleadoBusiness.insert(dto);

        assertTrue(resultado);
        ArgumentCaptor<Empleado> captor = ArgumentCaptor.forClass(Empleado.class);
        verify(empleadoRepository).save(captor.capture());

        Empleado guardado = captor.getValue();
        assertNotEquals("claveSegura123", guardado.getPassword());
        assertTrue(guardado.getPassword().startsWith("$2"));
        assertTrue(empleadoBusiness.verifyPassword("claveSegura123", guardado.getPassword()));
        assertFalse(empleadoBusiness.verifyPassword("claveIncorrecta", guardado.getPassword()));
    }

    @Test
    void verifyPasswordMantieneCompatibilidadConTextoPlanoLegado() {
        assertTrue(empleadoBusiness.verifyPassword("123456", "123456"));
        assertFalse(empleadoBusiness.verifyPassword("654321", "123456"));
    }

    @Test
    void getAllNoDebeExponerPasswordEnDtos() {
        Empleado emp = new Empleado();
        emp.setIdEmpleado("11111111-1111-1111-1111-111111111111");
        emp.setNombre("Pedro");
        emp.setPassword("$2a$12$hashSecretoNoExponer");
        emp.setRol("EMPLEADO");
        emp.setEstado(true);
        emp.setCreatedAt(new Timestamp(System.currentTimeMillis()));
        emp.setUpdatedAt(new Timestamp(System.currentTimeMillis()));

        when(empleadoRepository.findAll()).thenReturn(List.of(emp));

        List<DtoEmpleado> lista = empleadoBusiness.getAll();

        assertEquals(1, lista.size());
        assertNull(lista.get(0).getPassword());
        assertEquals("Pedro", lista.get(0).getNombre());
    }
}
