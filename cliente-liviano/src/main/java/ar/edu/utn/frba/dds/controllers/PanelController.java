package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientCamionImplementation;
import ar.edu.utn.frba.dds.clients.HttpClient.DonacionesHttpClient;
import ar.edu.utn.frba.dds.dto.DonacionDto;
import ar.edu.utn.frba.dds.dto.SegmentadaDTO;
import ar.edu.utn.frba.dds.server.Server;
import ar.edu.utn.frba.dds.vistas.Formato;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Inicio del panel del administrador: recorrido de las donaciones, estado de los camiones y
// lo que hay que atender. Cada bloque se carga por separado: si un servicio falla, el resto se ve igual.
public class PanelController {

  private static final int DIAS_AVISO_VENCIMIENTO = 7;
  private static final int MAX_DONACIONES_EN_AVISOS = 4;
  private static final int MAX_CAMIONES_EN_AVISOS = 3;

  private final GrpcClientCamionImplementation clientCamiones = Server.getClientCamiones();
  private final DonacionesHttpClient donaciones = new DonacionesHttpClient();

  public void mostrar(Context ctx) {
    Map<String, Object> modelo = new HashMap<>();
    modelo.put("logueado", true);

    String token = ctx.cookie("session");
    List<Map<String, Object>> pendientes = new ArrayList<>();

    // ----- Donaciones: por asignar -> en traslado -> entregadas -----
    try {
      List<DonacionDto> todas = donaciones.listarDonaciones(token);
      LocalDate hoy = LocalDate.now();
      LocalDate limite = hoy.plusDays(DIAS_AVISO_VENCIMIENTO);
      int porAsignar = 0;
      int enTraslado = 0;
      int entregadas = 0;
      int vencenEstaSemana = 0;
      List<Object[]> pendientesDeAsignar = new ArrayList<>();   // {fecha (puede ser null), donacion, segmentada}

      for (DonacionDto donacion : todas) {
        for (SegmentadaDTO s : donacion.getSegmentadas()) {
          switch (String.valueOf(s.getEstado())) {
            case "En depósito" -> {
              porAsignar++;
              LocalDate vence = fecha(s.getVencimiento());
              if (vence != null && !vence.isAfter(limite)) {
                vencenEstaSemana++;
              }
              pendientesDeAsignar.add(new Object[]{vence, donacion, s});
            }
            case "En traslado" -> enTraslado++;
            case "Entregada" -> entregadas++;
            default -> { }
          }
        }
      }

      modelo.put("porAsignar", porAsignar);
      modelo.put("vencenEstaSemana", vencenEstaSemana);
      modelo.put("enTraslado", enTraslado);
      modelo.put("entregadas", entregadas);

      // primero las que antes vencen; las que no tienen fecha van al final
      pendientesDeAsignar.sort(Comparator.comparing(o -> (LocalDate) o[0],
          Comparator.nullsLast(Comparator.naturalOrder())));
      for (Object[] o : pendientesDeAsignar.stream().limit(MAX_DONACIONES_EN_AVISOS).toList()) {
        LocalDate vence = (LocalDate) o[0];
        DonacionDto donacion = (DonacionDto) o[1];
        SegmentadaDTO s = (SegmentadaDTO) o[2];
        String detalle = "Donación #" + donacion.getId() + " · " + Formato.texto(s.getSubcategoria());
        String url = "/admin/donaciones?abierta=" + s.getId();

        if (vence == null) {
          pendientes.add(aviso(detalle + " · sin fecha de vencimiento", "Por asignar", "info", url));
        } else if (vence.isAfter(limite)) {
          pendientes.add(aviso(detalle + " · vence el " + Formato.fecha(vence.toString()),
              "Por asignar", "info", url));
        } else {
          long dias = ChronoUnit.DAYS.between(hoy, vence);
          String cuando = dias < 0 ? "vencida" : dias == 0 ? "vence hoy" : dias == 1 ? "vence mañana"
              : "vence en " + dias + " días";
          pendientes.add(aviso(detalle + " · " + cuando,
              dias <= 1 ? "Urgente" : "Pronto", dias <= 1 ? "urgente" : "pronto", url));
        }
      }
    } catch (Exception e) {
      modelo.put("errorDonaciones", "No se pudieron cargar las donaciones.");
    }

    // ----- Camiones: disponibles y en mantenimiento -----
    try {
      int disponibles = 0;
      int enMantenimiento = 0;
      int total = 0;
      int avisosCamiones = 0;

      var respuesta = clientCamiones.mostrarCamiones(token);
      if (respuesta.getExito()) {
        for (var c : respuesta.getCamiones().getCamionesList()) {
          total++;
          if ("DISPONIBLE".equals(c.getEstado())) disponibles++;
          if ("EN_MANTENIMIENTO".equals(c.getEstado())) {
            enMantenimiento++;
            if (avisosCamiones++ < MAX_CAMIONES_EN_AVISOS) {
              pendientes.add(aviso("Camión " + c.getPatente() + " · en mantenimiento",
                  "Logística", "info", "/admin/logistica?camion=" + c.getId()));
            }
          }
        }
      }

      modelo.put("camionesTotal", total);
      modelo.put("camionesDisponibles", disponibles);
      modelo.put("camionesMantenimiento", enMantenimiento);
    } catch (Exception e) {
      modelo.put("errorLogistica", "No se pudo conectar con logística.");
    }

    modelo.put("pendientes", pendientes);
    modelo.put("hayPendientes", !pendientes.isEmpty());

    ctx.render("admin/panel.hbs", modelo);
  }

  // una línea de la lista "Para atender hoy"
  private Map<String, Object> aviso(String texto, String etiqueta, String clase, String url) {
    Map<String, Object> a = new HashMap<>();
    a.put("texto", texto);
    a.put("etiqueta", etiqueta);
    a.put("clase", clase);
    a.put("url", url);
    return a;
  }

  private LocalDate fecha(String iso) {
    if (iso == null || iso.isBlank()) return null;
    try {
      return LocalDate.parse(iso);
    } catch (Exception e) {
      return null;
    }
  }
}
