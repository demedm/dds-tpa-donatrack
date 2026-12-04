package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.model.Camion;
import ar.edu.utn.frba.dds.model.monitoreo.Ubicacion;
import ar.edu.utn.frba.dds.repositories.CamionRepositorio;
import ar.edu.utn.frba.dds.repositories.monitoreo.MonitoreoRepositorio;
import ar.edu.utn.frba.dds.scripts.dto.TelemetriaDto;
import com.monitoreoServiceGrpc.grpc.UbicacionCamionEvento;
import io.javalin.http.Context;

import java.time.temporal.TemporalField;

public class MonitoreoController {

  public void recepcionarTelemetria(Context ctx) {
    String patente = ctx.pathParam("patente");
    TelemetriaDto telemetria = ctx.bodyAsClass(TelemetriaDto.class);

    if (!patente.equals(telemetria.getPatente())) {
      ctx.status(400).result("Inconsistencia en los datos de la patente.");
      return;
    }

    Camion camion = CamionRepositorio.Instance.buscarPorPatente(patente);
    if (camion == null) {
      ctx.status(404).result("Camión no encontrado.");
      return;
    }
    // var ubicacion = CamionRepositorio.Instance.verUbicacionDeCamion(camion);
    // ubicacion.actualizarUbicacion(telemetria.getLatitud(), telemetria.getLongitud());
    var ubicacion = new Ubicacion(camion, telemetria.getLatitud(), telemetria.getLongitud(),
        telemetria.getTimestampReporte());
    MonitoreoRepositorio.Instance.registrar(ubicacion);

    UbicacionCamionEvento ubi = UbicacionCamionEvento.newBuilder()
        .setPatente(telemetria.getPatente())
        .setLongitud(telemetria.getLongitud())
        .setLatitud(telemetria.getLatitud())
        .setTimestamp(telemetria.getTimestampReporte().toString())
        .build();
    MonitoreoRepositorio.Instance.publicar(ubi);
    ctx.status(200).result("Ubicación actualizada correctamente.");
  }
}