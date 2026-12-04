package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.clients.DistribuidorSse;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientCamionImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientGestionDonacionesImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientLogisticaImplementation;
import ar.edu.utn.frba.dds.dto.SegmentadaPanelDTO;
import ar.edu.utn.frba.dds.dto.UsuarioLogueado;
import ar.edu.utn.frba.dds.model.EstadoDonacion;
import ar.edu.utn.frba.dds.repositorios.JwtRepositorio;
import ar.edu.utn.frba.dds.repositorios.UbicacionesRepositorio;
import ar.edu.utn.frba.dds.scripts.dto.TelemetriaDto;
import ar.edu.utn.frba.dds.server.Server;
import ar.edu.utn.frba.dds.session.Rol;
import io.grpc.Status;
import io.javalin.http.Context;
import io.javalin.http.sse.SseClient;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

public class TelemetriaController {
  private static final GrpcClientLogisticaImplementation clientLogistica =
      Server.getClientLogistica();

  private static final GrpcClientGestionDonacionesImplementation gestionDonaciones =
      Server.getGestionDonaciones();

  private static final GrpcClientCamionImplementation clientCamiones =
      Server.getClientCamiones();
/*
  public void recepcionarTelemetria(Context ctx) {
    String patente = ctx.pathParam("patente");
    TelemetriaDto t = ctx.bodyAsClass(TelemetriaDto.class);

    if (!patente.equals(t.getPatente())) {
      ctx.status(400).result("Inconsistencia en los datos de la patente.");
      return;
    }
    if (t.getLatitud() < -90 || t.getLatitud() > 90
        || t.getLongitud() < -180 || t.getLongitud() > 180) {
      ctx.status(400).result("Coordenadas inválidas.");
      return;
    }

    String token = ctx.cookie("session");

    Status.Code resultado = clientLogistica.actualizarUbicacion( token, patente,
        t.getLatitud(), t.getLongitud());

    if (resultado == Status.Code.NOT_FOUND) {
      ctx.status(404).result("Camión no encontrado.");
      return;
    }
    if (resultado != Status.Code.OK) {
      ctx.status(502).result("No se pudo registrar la ubicación.");
      return;
    }

    // 2. Reflejar en el mapa
    UbicacionesRepositorio.Instance.guardar(patente, t.getLatitud(), t.getLongitud());
    ctx.status(200).result("Ubicación actualizada correctamente.");
  }

  public void iniciarRuta(@NotNull Context ctx) {
    String patente = ctx.pathParam("patente");
    String token = ctx.cookie("session");

    if (patente == null || patente.isBlank()) {
      ctx.status(400).result("La patente es obligatoria.");
      return;
    }

    Status.Code resultado = clientLogistica.iniciarRuta(patente);

    if (resultado == Status.Code.NOT_FOUND) {
      ctx.status(404).result("Camión no encontrado.");
      return;
    }

    if (resultado != Status.Code.OK) {
      ctx.status(502).result("No se pudo registrar el inicio de ruta.");
      return;
    }

    ctx.status(200).result("Inicio de ruta registrado correctamente.");
  }
*/
  public void agregarCliente(SseClient cliente) {
    UsuarioLogueado usuario;
    try {
      usuario = cliente.ctx().attribute("usuarioLogueado");
    } catch (Exception e) {
      cliente.sendEvent("error", "Token inválido o vencido");
      cliente.close();
      return;
    }

    if (usuario == null || usuario.getRol() == null) {
      cliente.sendEvent("error", "Usuario no autorizado");
      cliente.close();
      return;
    }

    if (usuario.getRol() == Rol.ADMIN) {
      DistribuidorSse.agregarCliente(cliente, true, Set.of());
      return;
    }

    // conseguir todas las donaciones que le corresponden
    List<SegmentadaPanelDTO> todas;

    if (usuario.getRol() == Rol.BENEFICIARIO) {
      todas = gestionDonaciones.listarDonacionesAsignadas(usuario.getId());
    } else {
      todas = gestionDonaciones.listarDonacionesDeDonante(usuario.getId());
    }

    if (todas.isEmpty()) {
      System.out.println("No hay donaciones para mostrar en el mapa.");
      DistribuidorSse.agregarCliente(cliente, false, Set.of());
      return;
    }

    var ids = todas.stream().filter(donacion ->
        donacion.getEstado().equals(EstadoDonacion.EN_TRASLADO.getNombre()))
        .map(SegmentadaPanelDTO::getId).toList();

    Set<String> patentes = clientCamiones.obtenerCamionesPorDonaciones(ids);
    DistribuidorSse.agregarCliente(cliente, false, patentes);
  }
}
