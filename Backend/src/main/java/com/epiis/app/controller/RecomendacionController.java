package com.epiis.app.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.epiis.app.service.RecomendacionBayesService;

@RestController
@RequestMapping("/api/recomendaciones")
@CrossOrigin(origins = {"http://localhost:4200", "https://polaris-frontend.netlify.app"})
public class RecomendacionController {

    private final RecomendacionBayesService recomendacionBayesService;

    @Autowired
    public RecomendacionController(RecomendacionBayesService recomendacionBayesService) {
        this.recomendacionBayesService = recomendacionBayesService;
    }

    @GetMapping("/carrito")
    public ResponseEntity<Map<String, Object>> recomendarCarrito(
            @RequestParam(name = "productos", required = false) List<String> productos,
            @RequestParam(name = "limit", defaultValue = "3") int limit) {
        return ResponseEntity.ok(recomendacionBayesService.recomendarParaCarrito(productos, limit));
    }

    @GetMapping("/prevision-insumos")
    public ResponseEntity<Map<String, Object>> previsionInsumos(
            @RequestParam(name = "dias", defaultValue = "1") int dias) {
        return ResponseEntity.ok(recomendacionBayesService.previsionInsumosCocina(dias));
    }
}
