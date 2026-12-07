package com.epiis.app;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Service
public class JwtService {

    @Value("${jwt.secret:miClaveSecretaMuySeguraDeAlMenos256BitsParaHS256Que1Tenga32Caracteres}")
    private String secretKey = "miClaveSecretaMuySeguraDeAlMenos256BitsParaHS256Que1Tenga32Caracteres";

    @Value("${jwt.expiration:86400000}")
    private long expiration = 86400000L;

    private SecretKey key;

    public JwtService() {
    }

    public JwtService(String secretKey, long expiration) {
        this.secretKey = secretKey;
        this.expiration = expiration;
        init();
    }

    @PostConstruct
    public void init() {
        this.key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    }

    private SecretKey getSigningKey() {
        if (this.key == null) {
            init();
        }
        return this.key;
    }

    /**
     * Genera un token JWT básico usando el nombre como subject.
     */
    public String generateToken(String nombre) {
        return createToken(new HashMap<>(), nombre);
    }

    /**
     * Genera un token JWT con idEmpleado (subject), nombre y rol.
     */
    public String generateToken(String idEmpleado, String nombre, String rol) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("rol", rol != null ? rol : "EMPLEADO");
        claims.put("nombre", nombre);
        return createToken(claims, idEmpleado);
    }

    private String createToken(Map<String, Object> claims, String subject) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String getIdEmpleadoFromToken(String token) {
        return getAllClaimsFromToken(token).getSubject();
    }

    public String getRolFromToken(String token) {
        Object rol = getAllClaimsFromToken(token).get("rol");
        return rol != null ? rol.toString() : null;
    }

    public String getNombreFromToken(String token) {
        Object nombre = getAllClaimsFromToken(token).get("nombre");
        return nombre != null ? nombre.toString() : getAllClaimsFromToken(token).getSubject();
    }

    public boolean isTokenValid(String token) {
        try {
            Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isTokenExpired(String token) {
        try {
            Date exp = getAllClaimsFromToken(token).getExpiration();
            return exp == null || exp.before(new Date());
        } catch (Exception e) {
            return true;
        }
    }

    private Claims getAllClaimsFromToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
