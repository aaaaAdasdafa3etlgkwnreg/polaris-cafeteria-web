package com.epiis.app;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "miClaveSecretaMuySeguraDeAlMenos256BitsParaHS256Que1Tenga32Caracteres";

    @Test
    void generarYValidarTokenConClaimsCompletos() {
        JwtService jwtService = new JwtService(SECRET, 3600_000L);

        String token = jwtService.generateToken("emp-001", "Pedro", "SUPERADMIN");

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertFalse(jwtService.isTokenExpired(token));
        assertEquals("emp-001", jwtService.getIdEmpleadoFromToken(token));
        assertEquals("Pedro", jwtService.getNombreFromToken(token));
        assertEquals("SUPERADMIN", jwtService.getRolFromToken(token));
    }

    @Test
    void rechazarTokenExpiradoOAlterado() {
        JwtService expiredService = new JwtService(SECRET, -5000L);
        String expiredToken = expiredService.generateToken("emp-002", "Ana", "EMPLEADO");

        assertFalse(expiredService.isTokenValid(expiredToken));
        assertTrue(expiredService.isTokenExpired(expiredToken));

        JwtService validService = new JwtService(SECRET, 3600_000L);
        assertFalse(validService.isTokenValid(expiredToken + "tamper"));
    }
}
