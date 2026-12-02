package com.example.seven.AmbiGPSBeta.service;

import com.example.seven.AmbiGPSBeta.model.Reciclaje;
import com.example.seven.AmbiGPSBeta.model.SolicitudRecoleccion;
import com.example.seven.AmbiGPSBeta.model.TipoMaterial;
import com.example.seven.AmbiGPSBeta.model.Usuario;
import com.example.seven.AmbiGPSBeta.repository.ReciclajeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ComprobanteDatosServiceTest {

    private final ReciclajeRepository repositorio = mock(ReciclajeRepository.class);
    private final ComprobanteDatosService servicio = new ComprobanteDatosService(repositorio);

    @Test
    void reciclajeInexistenteProduce404() {
        when(repositorio.findById(20L)).thenReturn(Optional.empty());
        var error = assertThrows(ResponseStatusException.class, () -> servicio.cargar(20L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void solicitudSinRecicladorProduce409() {
        Reciclaje reciclaje = preparar();
        reciclaje.getSolicitud().setReciclador(null);
        var error = assertThrows(ResponseStatusException.class, () -> servicio.cargar(20L));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void usaLosDatosPersistidosDelReciclajeYSuSolicitud() {
        Reciclaje reciclaje = preparar();
        var datos = servicio.cargar(20L);

        assertEquals(20L, datos.idReciclaje());
        assertEquals(10L, datos.idSolicitud());
        assertEquals("Ciudadano", datos.ciudadano());
        assertEquals("Reciclador", datos.reciclador());
        assertEquals("Vidrio", datos.material());
        assertEquals(reciclaje.getPesoKg(), datos.pesoKg());
        assertEquals(reciclaje.getFechaRegistro(), datos.fechaRecoleccion());
    }

    private Reciclaje preparar() {
        Usuario ciudadano = new Usuario();
        ciudadano.setNombreCompleto("Ciudadano");
        Usuario reciclador = new Usuario();
        reciclador.setNombreCompleto("Reciclador");
        SolicitudRecoleccion solicitud = new SolicitudRecoleccion();
        solicitud.setIdSolicitud(10L);
        solicitud.setUsuario(ciudadano);
        solicitud.setReciclador(reciclador);
        solicitud.setTipoMaterial(new TipoMaterial("Vidrio", "Botellas"));
        Reciclaje reciclaje = new Reciclaje();
        reciclaje.setIdReciclaje(20L);
        reciclaje.setSolicitud(solicitud);
        reciclaje.setPesoKg(new BigDecimal("2.50"));
        when(repositorio.findById(20L)).thenReturn(Optional.of(reciclaje));
        return reciclaje;
    }
}
