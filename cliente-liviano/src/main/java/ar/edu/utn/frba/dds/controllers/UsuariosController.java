package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientGestionDonacionesImplementation;
import ar.edu.utn.frba.dds.clients.HttpClient.DonacionesHttpClient;
import ar.edu.utn.frba.dds.dto.DonacionDto;
import ar.edu.utn.frba.dds.dto.DonanteDTO;
import ar.edu.utn.frba.dds.dto.EntidadDTO;
import ar.edu.utn.frba.dds.dto.SegmentadaDTO;
import ar.edu.utn.frba.dds.vistas.Formato;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// Pestaña "Usuarios" del panel del administrador: directorio de donantes y de entidades
// beneficiarias, con buscador, filtros, paginación y una ficha al costado.
public class UsuariosController {

  private static final int POR_PAGINA = 10;
  private static final long DIAS_INACTIVIDAD = 20;   // igual que el aviso automático a donantes

  private final GrpcClientGestionDonacionesImplementation gestionDonaciones =
      new GrpcClientGestionDonacionesImplementation();
  private final DonacionesHttpClient donaciones = new DonacionesHttpClient();

  public void mostrar(Context ctx) {
    Map<String, Object> modelo = new HashMap<>();

    boolean verEntidades = "entidades".equals(ctx.queryParam("tipo"));
    String tipo = verEntidades ? "entidades" : "donantes";
    String q = parametro(ctx, "q");
    String filtro = parametro(ctx, "filtro");

    String importacion = ctx.queryParam("importacion");
    if ("ok".equals(importacion)) {
      modelo.put("exito", "Donantes importados correctamente.");
    } else if ("error-archivo".equals(importacion)) {
      modelo.put("error", "No se recibió ningún archivo.");
    } else if ("error".equals(importacion)) {
      modelo.put("error", "No se pudo importar el archivo. Revisá que sea un CSV válido.");
    }

    modelo.put("verDonantes", !verEntidades);
    modelo.put("verEntidades", verEntidades);
    modelo.put("q", q);

    try {
      List<DonacionDto> todas = donaciones.listarDonaciones(ctx.cookie("session"));

      List<Map<String, Object>> donantes = filasDonantes(gestionDonaciones.listarDonantes(), todas);
      List<Map<String, Object>> entidades = filasEntidades(gestionDonaciones.listarEntidades(), todas);
      modelo.put("cantidadDonantes", donantes.size());
      modelo.put("cantidadEntidades", entidades.size());

      List<Map<String, Object>> lista = verEntidades ? entidades : donantes;
      List<Map<String, Object>> filtradas = filtrar(lista, q, filtro, verEntidades);

      modelo.put("opcionesFiltro", opcionesFiltro(verEntidades, filtro));
      modelo.put("hayFiltros", !q.isEmpty() || !filtro.isEmpty());

      String consulta = "?tipo=" + tipo
          + (q.isEmpty() ? "" : "&q=" + codificar(q))
          + (filtro.isEmpty() ? "" : "&filtro=" + codificar(filtro));

      modelo.put("filas", paginar(filtradas, numero(ctx, "pagina"), consulta, modelo));

      // ficha de la derecha: ?abierta=ID (se busca en la lista completa, no en la filtrada)
      Long abierta = numeroLargo(ctx.queryParam("abierta"));
      if (abierta != null) {
        lista.stream()
            .filter(f -> abierta.equals(f.get("id")))
            .findFirst()
            .ifPresent(f -> {
              f.put("elegida", true);
              modelo.put("seleccion", f);
            });
      }
    } catch (Exception e) {
      modelo.put("error", "No se pudo conectar con el servicio de Donaciones.");
    }

    ctx.render("admin/usuarios.hbs", modelo);
  }

  // ----- donantes -----

  public List<Map<String, Object>> filasDonantes(List<DonanteDTO> donantes, List<DonacionDto> todas) {
    List<Map<String, Object>> filas = new ArrayList<>();

    for (DonanteDTO d : donantes) {
      Map<String, Object> f = new HashMap<>();
      f.put("id", d.getId());
      f.put("nombre", d.getNombreIdentificador());
      f.put("nombreUrl", codificar(String.valueOf(d.getNombreIdentificador())));

      boolean juridica = "JURIDICA".equals(d.getTipoPersona());
      f.put("tipo", juridica ? "Jurídica" : "Física");
      f.put("rubro", vacioASinDato(d.getRubro()));
      f.put("esJuridica", juridica);
      f.put("mail", vacioASinDato(d.getMail()));
      f.put("telefono", vacioASinDato(d.getTelefono()));
      f.put("medio", d.getMedioPreferido() == null || d.getMedioPreferido().isBlank()
          ? "—" : Formato.texto(d.getMedioPreferido()));

      Long dias = diasDesde(d.getUltimaActividad());
      f.put("ultimaActividad", dias == null ? "Sin actividad" : Formato.fecha(d.getUltimaActividad()));
      f.put("hace", dias == null ? "sin actividad" : dias == 0 ? "hoy" : "hace " + dias + (dias == 1 ? " día" : " días"));
      f.put("dias", dias);
      boolean inactivo = dias != null && dias > DIAS_INACTIVIDAD;
      f.put("inactivo", inactivo);
      f.put("claseActividad", dias == null ? "chip-neutro" : inactivo ? "chip-aviso" : "chip-ok");

      List<DonacionDto> suyas = todas.stream()
          .filter(don -> don.getDonanteId() == d.getId())
          .sorted(Comparator.comparing(DonacionDto::getId, Comparator.nullsLast(Comparator.reverseOrder())))
          .toList();
      f.put("donaciones", suyas.size());
      f.put("ultimas", partes(suyas.stream()
          .flatMap(don -> don.getSegmentadas().stream().map(s -> parte(don, s)))
          .limit(6)
          .toList()));
      f.put("hayUltimas", !suyas.isEmpty());
      filas.add(f);
    }
    filas.sort(Comparator.comparing(f -> String.valueOf(f.get("nombre")).toLowerCase()));
    return filas;
  }

  // ----- entidades -----

  public List<Map<String, Object>> filasEntidades(List<EntidadDTO> entidades, List<DonacionDto> todas) {
    List<Map<String, Object>> filas = new ArrayList<>();

    for (EntidadDTO e : entidades) {
      Map<String, Object> f = new HashMap<>();
      f.put("id", e.getId());
      f.put("nombre", e.getRazonSocial());
      f.put("tipo", Formato.texto(e.getTipo()));
      f.put("direccion", vacioASinDato(e.getDireccion()));
      f.put("telefono", vacioASinDato(e.getTelefono()));
      List<String> mails = e.getMailsList();
      f.put("mails", mails == null || mails.isEmpty() ? "—" : String.join(", ", mails));
      f.put("nombreUrl", codificar(String.valueOf(e.getRazonSocial())));
      f.put("necesidades", e.getNecesidadesAbiertas());
      f.put("necesidadesTxt", e.getNecesidadesAbiertas() == 1 ? "1 abierta" : e.getNecesidadesAbiertas() + " abiertas");
      f.put("recibio", e.getDonacionesTrimestre());
      f.put("recibioTxt", e.getDonacionesTrimestre() == 1 ? "1 donación" : e.getDonacionesTrimestre() + " donaciones");
      f.put("sinDonaciones", e.getDonacionesTrimestre() == 0);

      List<Map<String, Object>> recibidas = new ArrayList<>();
      for (DonacionDto don : todas) {
        for (SegmentadaDTO s : don.getSegmentadas()) {
          if (Objects.equals(e.getId(), s.getEntidadAsignadaId())) {
            recibidas.add(parte(don, s));
          }
        }
      }
      recibidas.sort(Comparator.comparing((Map<String, Object> p) -> (Long) p.get("donacionId")).reversed());
      f.put("totalRecibidas", recibidas.size());
      f.put("recibidas", partes(recibidas.stream().limit(6).toList()));
      f.put("hayRecibidas", !recibidas.isEmpty());
      filas.add(f);
    }
    filas.sort(Comparator.comparing(f -> String.valueOf(f.get("nombre")).toLowerCase()));
    return filas;
  }

  // una línea de "últimas donaciones" / "donaciones que recibió"
  private Map<String, Object> parte(DonacionDto don, SegmentadaDTO s) {
    Map<String, Object> p = new HashMap<>();
    p.put("donacionId", don.getId());
    p.put("bien", Formato.texto(s.getSubcategoria()));
    p.put("cantidad", Formato.cantidad(s.getCantidad() == null ? BigDecimal.ZERO : s.getCantidad(), s.getUnidad()));
    p.put("estado", s.getEstado());
    p.put("badge", Formato.badge(s.getEstado()));
    return p;
  }

  private List<Map<String, Object>> partes(List<Map<String, Object>> lista) {
    return new ArrayList<>(lista);
  }

  // ----- filtros -----

  private List<Map<String, Object>> filtrar(List<Map<String, Object>> filas, String q, String filtro,
                                            boolean entidades) {
    String buscado = sinTildes(q);
    List<Map<String, Object>> resultado = new ArrayList<>();

    for (Map<String, Object> f : filas) {
      if (!buscado.isEmpty() && !coincide(f, buscado, entidades)) continue;
      if (!cumpleFiltro(f, filtro, entidades)) continue;
      resultado.add(f);
    }
    return resultado;
  }

  private boolean coincide(Map<String, Object> f, String buscado, boolean entidades) {
    List<String> campos = entidades
        ? List.of("nombre", "tipo", "direccion", "mails")
        : List.of("nombre", "mail", "rubro");

    for (String campo : campos) {
      Object valor = f.get(campo);
      if (valor != null && sinTildes(valor.toString()).contains(buscado)) {
        return true;
      }
    }
    return false;
  }

  private boolean cumpleFiltro(Map<String, Object> f, String filtro, boolean entidades) {
    if (filtro.isEmpty()) return true;

    if (entidades) {
      return switch (filtro) {
        case "conNecesidades" -> (int) f.get("necesidades") > 0;
        case "pocoAtendidas" -> Boolean.TRUE.equals(f.get("sinDonaciones"));
        default -> true;
      };
    }
    return switch (filtro) {
      case "inactivos" -> Boolean.TRUE.equals(f.get("inactivo"));
      case "sinDonaciones" -> (int) f.get("donaciones") == 0;
      default -> true;
    };
  }

  private List<Map<String, Object>> opcionesFiltro(boolean entidades, String elegido) {
    Map<String, String> opciones = new java.util.LinkedHashMap<>();
    if (entidades) {
      opciones.put("conNecesidades", "Con necesidades abiertas");
      opciones.put("pocoAtendidas", "Sin donaciones en 3 meses");
    } else {
      opciones.put("inactivos", "Inactivos (más de " + DIAS_INACTIVIDAD + " días)");
      opciones.put("sinDonaciones", "Sin donaciones");
    }

    List<Map<String, Object>> lista = new ArrayList<>();
    for (Map.Entry<String, String> e : opciones.entrySet()) {
      Map<String, Object> o = new HashMap<>();
      o.put("valor", e.getKey());
      o.put("texto", e.getValue());
      o.put("elegida", e.getKey().equals(elegido));
      lista.add(o);
    }
    return lista;
  }

  // ----- paginación -----

  private List<Map<String, Object>> paginar(List<Map<String, Object>> filas, int pagina, String consulta,
                                            Map<String, Object> modelo) {
    int total = filas.size();
    int totalPaginas = Math.max(1, (int) Math.ceil(total / (double) POR_PAGINA));
    int actual = Math.min(Math.max(pagina, 1), totalPaginas);
    int desde = (actual - 1) * POR_PAGINA;
    int hasta = Math.min(desde + POR_PAGINA, total);

    boolean hayFiltros = Boolean.TRUE.equals(modelo.get("hayFiltros"));
    modelo.put("hayPaginas", totalPaginas > 1);
    modelo.put("mostrarPie", totalPaginas > 1 || hayFiltros);
    modelo.put("pagina", actual);
    modelo.put("totalPaginas", totalPaginas);
    modelo.put("desde", total == 0 ? 0 : desde + 1);
    modelo.put("hasta", hasta);
    modelo.put("totalFiltradas", total);
    modelo.put("urlAnterior", actual > 1 ? "/admin/usuarios" + consulta + "&pagina=" + (actual - 1) : null);
    modelo.put("urlSiguiente", actual < totalPaginas ? "/admin/usuarios" + consulta + "&pagina=" + (actual + 1) : null);
    modelo.put("consulta", actual > 1 ? consulta + "&pagina=" + actual : consulta);

    return new ArrayList<>(filas.subList(desde, hasta));
  }

  // ----- utilidades -----

  private String parametro(Context ctx, String nombre) {
    String valor = ctx.queryParam(nombre);
    return valor == null ? "" : valor.trim();
  }

  private int numero(Context ctx, String nombre) {
    try {
      return Integer.parseInt(ctx.queryParam(nombre));
    } catch (NumberFormatException e) {
      return 1;
    }
  }

  private Long numeroLargo(String texto) {
    try {
      return texto == null ? null : Long.parseLong(texto);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private String codificar(String valor) {
    return URLEncoder.encode(valor, StandardCharsets.UTF_8);
  }

  private String vacioASinDato(String valor) {
    return valor == null || valor.isBlank() ? "—" : valor;
  }

  // días desde una fecha ISO hasta hoy; null si no hay fecha
  private Long diasDesde(String iso) {
    if (iso == null || iso.isBlank()) return null;
    try {
      return Math.max(0, ChronoUnit.DAYS.between(LocalDate.parse(iso), LocalDate.now()));
    } catch (Exception e) {
      return null;
    }
  }

  private String sinTildes(String texto) {
    return Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "")
        .toLowerCase();
  }
}
