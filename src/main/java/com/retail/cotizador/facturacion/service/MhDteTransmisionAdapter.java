package com.retail.cotizador.facturacion.service;

import com.retail.cotizador.empresas.entity.Empresa;
import com.retail.cotizador.facturacion.entity.EstadoDte;
import com.retail.cotizador.facturacion.entity.Factura;
import com.retail.cotizador.sucursales.entity.Sucursal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

/**
 * Adaptador para transmisión de DTE al Ministerio de Hacienda (MH).
 * Si dte.mh.habilitado=false (modo local/pruebas), genera el JSON oficial y simula respuesta PROCESADO
 * con sello de recepción. Si está habilitado, transmite al endpoint MH con fallback automático a CONTINGENCIA.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MhDteTransmisionAdapter implements DteTransmisionPort {

    private final DteJsonBuilderService jsonBuilderService;

    @Value("${dte.mh.habilitado:false}")
    private boolean mhHabilitado;

    @Value("${dte.mh.url-recepcion:https://apitest.dtes.mh.gob.sv/fesv/recepciondte}")
    private String mhUrlRecepcion;

    @Value("${dte.mh.url-anulacion:https://apitest.dtes.mh.gob.sv/fesv/anulardte}")
    private String mhUrlAnulacion;

    @Override
    public DteTransmisionResult transmitirDte(Factura factura, Empresa empresa, Sucursal sucursal) {
        String jsonDte = jsonBuilderService.construirJsonDte(factura, empresa, sucursal);

        if (!mhHabilitado) {
            String selloSimulado = "MH-SIM-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
            return DteTransmisionResult.builder()
                    .estadoResultante(EstadoDte.TRANSMITIDO_MH)
                    .selloRecibido(selloSimulado)
                    .codigoRespuestaMh("000")
                    .mensaje("DTE procesado en modo local/simulado (dte.mh.habilitado=false)")
                    .jsonDteFirmado(jsonDte)
                    .respuestaRawJson("{\"estado\":\"PROCESADO\",\"selloRecibido\":\"" + selloSimulado + "\"}")
                    .build();
        }

        try {
            RestClient client = RestClient.create();
            @SuppressWarnings("unchecked")
            Map<String, Object> response = client.post()
                    .uri(mhUrlRecepcion)
                    .body(Map.of(
                            "ambiente", empresa.getAmbienteDte() != null ? empresa.getAmbienteDte() : "00",
                            "idEnvio", 1,
                            "version", 1,
                            "tipoDte", factura.getTipoDte().getCodigoMh(),
                            "documento", jsonDte
                    ))
                    .retrieve()
                    .body(Map.class);

            String sello = response != null && response.get("selloRecibido") != null
                    ? response.get("selloRecibido").toString()
                    : null;
            return DteTransmisionResult.builder()
                    .estadoResultante(sello != null ? EstadoDte.TRANSMITIDO_MH : EstadoDte.RECHAZADO)
                    .selloRecibido(sello)
                    .codigoRespuestaMh(response != null && response.get("codigoMsg") != null ? response.get("codigoMsg").toString() : "000")
                    .mensaje(response != null && response.get("descripcionMsg") != null ? response.get("descripcionMsg").toString() : "Respuesta MH recibida")
                    .jsonDteFirmado(jsonDte)
                    .respuestaRawJson(String.valueOf(response))
                    .build();
        } catch (Exception ex) {
            log.warn("Fallo de comunicación con MH para DTE {}. Se activa modo CONTINGENCIA: {}", factura.getNumeroControl(), ex.getMessage());
            return DteTransmisionResult.builder()
                    .estadoResultante(EstadoDte.CONTINGENCIA)
                    .codigoRespuestaMh("CONTINGENCIA")
                    .mensaje("Sin conexión con MH; emitido en contingencia: " + ex.getMessage())
                    .jsonDteFirmado(jsonDte)
                    .respuestaRawJson("{\"error\":\"" + ex.getMessage().replace("\"", "'") + "\"}")
                    .build();
        }
    }

    @Override
    public DteTransmisionResult invalidarDte(Factura factura, Empresa empresa, Sucursal sucursal, String motivo) {
        if (!mhHabilitado) {
            String selloAnulacion = "MH-INV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase();
            return DteTransmisionResult.builder()
                    .estadoResultante(EstadoDte.INVALIDADO)
                    .selloRecibido(selloAnulacion)
                    .codigoRespuestaMh("000")
                    .mensaje("Evento de invalidación procesado en modo local/simulado. Motivo: " + motivo)
                    .jsonDteFirmado(factura.getJsonDteFirmado())
                    .respuestaRawJson("{\"estado\":\"INVALIDADO\",\"motivo\":\"" + motivo + "\"}")
                    .build();
        }

        try {
            RestClient client = RestClient.create();
            @SuppressWarnings("unchecked")
            Map<String, Object> response = client.post()
                    .uri(mhUrlAnulacion)
                    .body(Map.of(
                            "ambiente", empresa.getAmbienteDte() != null ? empresa.getAmbienteDte() : "00",
                            "codigoGeneracion", factura.getCodigoGeneracion(),
                            "motivo", motivo
                    ))
                    .retrieve()
                    .body(Map.class);

            return DteTransmisionResult.builder()
                    .estadoResultante(EstadoDte.INVALIDADO)
                    .selloRecibido(response != null && response.get("selloRecibido") != null ? response.get("selloRecibido").toString() : factura.getSelloRecibido())
                    .codigoRespuestaMh("000")
                    .mensaje("DTE invalidado ante Ministerio de Hacienda")
                    .jsonDteFirmado(factura.getJsonDteFirmado())
                    .respuestaRawJson(String.valueOf(response))
                    .build();
        } catch (Exception ex) {
            throw new IllegalStateException("No fue posible invalidar el DTE ante el Ministerio de Hacienda: " + ex.getMessage(), ex);
        }
    }
}
