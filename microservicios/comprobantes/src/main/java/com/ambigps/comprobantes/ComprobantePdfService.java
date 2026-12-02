package com.ambigps.comprobantes;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

@Service
public class ComprobantePdfService {

    private static final float MARGEN = 48;
    private static final float ANCHO_TEXTO = PDRectangle.LETTER.getWidth() - 2 * MARGEN;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public byte[] generar(ComprobanteRequest datos) throws IOException {
        try (PDDocument documento = new PDDocument();
             var fuenteArchivo = new ClassPathResource("fonts/NotoSans-Regular.ttf").getInputStream();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            PDType0Font fuente = PDType0Font.load(documento, fuenteArchivo);
            PDDocumentInformation informacion = new PDDocumentInformation();
            informacion.setTitle("Comprobante de recolección AmbiGPS");
            informacion.setAuthor("AmbiGPS");
            documento.setDocumentInformation(informacion);

            PDPage pagina = new PDPage(PDRectangle.LETTER);
            documento.addPage(pagina);
            try (PDPageContentStream lienzo = new PDPageContentStream(documento, pagina)) {
                lienzo.setNonStrokingColor(new Color(15, 108, 87));
                escribir(lienzo, fuente, "AmbiGPS", 23, 735);
                lienzo.setNonStrokingColor(new Color(25, 38, 48));
                escribir(lienzo, fuente, "Comprobante de recolección", 17, 698);
                lienzo.setStrokingColor(new Color(15, 108, 87));
                lienzo.moveTo(MARGEN, 678);
                lienzo.lineTo(PDRectangle.LETTER.getWidth() - MARGEN, 678);
                lienzo.stroke();

                float y = 650;
                y = escribir(lienzo, fuente, "Solicitud #" + datos.idSolicitud()
                        + "   |   Reciclaje #" + datos.idReciclaje(), 11, y);
                y = escribir(lienzo, fuente, "Fecha de recolección: "
                        + FECHA.format(datos.fechaRecoleccion()), 11, y - 10);
                y = escribir(lienzo, fuente, "Ciudadano: " + datos.ciudadano(), 11, y - 20);
                y = escribir(lienzo, fuente, "Reciclador: " + datos.reciclador(), 11, y - 10);
                y = escribir(lienzo, fuente, "Material: " + datos.material(), 11, y - 20);
                y = escribir(lienzo, fuente, "Peso registrado: "
                        + datos.pesoKg().toPlainString() + " kg", 14, y - 10);
                if (datos.descripcion() != null && !datos.descripcion().isBlank()) {
                    escribir(lienzo, fuente, "Descripción: " + datos.descripcion(), 11, y - 20);
                }

                lienzo.setNonStrokingColor(new Color(85, 98, 108));
                escribir(lienzo, fuente, "Documento generado con los datos suministrados por el solicitante.",
                        9, 65);
            }
            documento.save(salida);
            return salida.toByteArray();
        }
    }

    private float escribir(PDPageContentStream lienzo, PDType0Font fuente,
                           String texto, float tamano, float y) throws IOException {
        String limpio = texto.replaceAll("\\p{Cntrl}", " ").strip();
        StringBuilder linea = new StringBuilder();
        lienzo.beginText();
        lienzo.setFont(fuente, tamano);
        lienzo.newLineAtOffset(MARGEN, y);
        for (int punto : limpio.codePoints().toArray()) {
            String caracter = new String(Character.toChars(punto));
            float ancho;
            try {
                ancho = fuente.getStringWidth(linea + caracter) / 1000 * tamano;
            } catch (IllegalArgumentException error) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "El texto contiene caracteres que la fuente no puede representar.", error);
            }
            if (ancho > ANCHO_TEXTO) {
                int espacio = linea.lastIndexOf(" ");
                String imprimir = espacio > 0 ? linea.substring(0, espacio) : linea.toString();
                lienzo.showText(imprimir);
                linea = espacio > 0 ? new StringBuilder(linea.substring(espacio + 1)) : new StringBuilder();
                lienzo.newLineAtOffset(0, -tamano * 1.5f);
                y -= tamano * 1.5f;
            }
            linea.append(caracter);
        }
        lienzo.showText(linea.toString());
        lienzo.endText();
        return y - tamano * 1.5f;
    }
}
