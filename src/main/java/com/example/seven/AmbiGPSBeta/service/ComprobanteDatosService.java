package com.example.seven.AmbiGPSBeta.service;

import com.example.seven.AmbiGPSBeta.dto.ComprobanteRequest;
import com.example.seven.AmbiGPSBeta.repository.ReciclajeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ComprobanteDatosService {

    private final ReciclajeRepository reciclajes;

    public ComprobanteDatosService(ReciclajeRepository reciclajes) {
        this.reciclajes = reciclajes;
    }

    @Transactional(readOnly = true)
    public ComprobanteRequest cargar(Long idReciclaje) {
        var reciclaje = reciclajes.findById(idReciclaje)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe el registro de reciclaje solicitado."));
        var solicitud = reciclaje.getSolicitud();
        if (solicitud == null || solicitud.getUsuario() == null || solicitud.getTipoMaterial() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La solicitud no tiene los datos necesarios para generar el comprobante.");
        }
        if (solicitud.getReciclador() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La solicitud todavía no tiene un reciclador asignado.");
        }

        return new ComprobanteRequest(solicitud.getIdSolicitud(), reciclaje.getIdReciclaje(),
                reciclaje.getFechaRegistro(), solicitud.getUsuario().getNombreCompleto(),
                solicitud.getReciclador().getNombreCompleto(), solicitud.getTipoMaterial().getNombre(),
                reciclaje.getPesoKg(), reciclaje.getDescripcion());
    }
}
