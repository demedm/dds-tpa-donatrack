package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientNecesidadImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientPlaniImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientGestionDonacionesImplementation;
import ar.edu.utn.frba.dds.clients.HttpClient.DonacionesHttpClient;
import ar.edu.utn.frba.dds.dto.DonacionDto;
import ar.edu.utn.frba.dds.dto.EntidadDTO;
import ar.edu.utn.frba.dds.dto.NecesidadDto;
import ar.edu.utn.frba.dds.dto.PeticionDto;
import ar.edu.utn.frba.dds.dto.RankingDTO;
import ar.edu.utn.frba.dds.dto.SegmentadaDTO;
import ar.edu.utn.frba.dds.dto.UsuarioLogueado;
import ar.edu.utn.frba.dds.server.Server;
import ar.edu.utn.frba.dds.vistas.Formato;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.planificacionServiceGrpc.grpc.DonacionAPlanificar;
import io.javalin.http.Context;
import io.javalin.http.UploadedFile;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.text.Normalizer;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class AdminController {

  private final DonacionesHttpClient donaciones = new DonacionesHttpClient();
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final GrpcClientGestionDonacionesImplementation gestionDonaciones =
      Server.getGestionDonaciones();
  private static final GrpcClientPlaniImplementation clientPlanificacion =
      Server.getClientPlanificacion();
  private final GrpcClientNecesidadImplementation clientNecesidades =
      Server.getClientNecesidad();

  public static GrpcClientPlaniImplementation getClientPlanificacion() {
    return clientPlanificacion;
  }

  public void administracion(@NotNull Context ctx) {
    Map<String, Object> modelo = new HashMap<>();
    UsuarioLogueado usuario = ctx.attribute("usuarioLogueado");
    System.out.println("Usuario autenticado: " + usuario);
    modelo.put("logueado", usuario != null);
    ctx.render("admin/administracion.hbs");
  }

  public void importarDonantesDesdeCsv(@NotNull Context ctx) {
    Map<String, Object> modelo = new HashMap<>();

    try {
      UploadedFile archivo = ctx.uploadedFile("archivo");

      if (archivo == null) {
        ctx.status(400);
        modelo.put("error", "No se recibió ningún archivo");
        ctx.render("admin/administracion.hbs", modelo);
        return;
      }
      String token = ctx.cookie("session");
      HttpResponse<String> response = donaciones.importarDonantes(archivo, token);
      ctx.status(response.statusCode());
      if (response.statusCode() >= 200 && response.statusCode() < 300) {
        modelo.put("exito", "Donantes cargados con éxito!");
      } else {
        modelo.put("error", "Error al importar: " + response.body());
      }
    } catch (Exception e) {
      ctx.status(500);
      modelo.put("error", "Error al importar donantes: " + e.getMessage());
    }
    ctx.render("admin/administracion.hbs", modelo);
  }

  public void mostrarDonaciones(Context ctx) {
    String token = ctx.cookie("session");
    Map<String, Object> modelo = new HashMap<>();
    modelo.put("registrada", ctx.queryParam("registrada"));
    modelo.put("asignada", ctx.queryParam("asignada"));
    modelo.put("errorAsignacion", "asignacion".equals(ctx.queryParam("error")));
    modelo.put("errorLogistica","error".equals(ctx.queryParam("logistica")));

    String vencidas = ctx.queryParam("vencidas");
    if (vencidas != null && !vencidas.equals("0")) {
      modelo.put("vencidas", vencidas);
    }

    String noVencidas = ctx.queryParam("noVencidas");
    if (noVencidas != null && !noVencidas.equals("0")) {
      modelo.put("noVencidas", noVencidas);
    }
    modelo.put("errorSinSeleccion", "sinSeleccion".equals(ctx.queryParam("error")));

    try {
      List<DonacionDto> todas = donaciones.listarDonaciones(token);

      Map<Long, String> nombresEntidades = new HashMap<>();

      try {
        for (EntidadDTO entidad : gestionDonaciones.listarEntidades()) {
          nombresEntidades.put(entidad.getId(), entidad.getRazonSocial());
        }
      } catch (Exception e) {
        modelo.put("error", "No se pudieron cargar las entidades: " + e.getMessage());
      }

      List<Map<String, Object>> pendientes = new ArrayList<>();
      List<Map<String, Object>> otras = new ArrayList<>();

      for (DonacionDto donacion : todas) {
        for (SegmentadaDTO segmentada : donacion.getSegmentadas()) {

          Map<String, Object> fila = fila(donacion, segmentada, nombresEntidades);

          if ("En depósito".equals(segmentada.getEstado())) {
            pendientes.add(fila);
          } else {
            otras.add(fila);
          }


        }
      }

      pendientes.sort(Comparator.comparing(
          (Map<String,Object> f) -> (String) f.get("vencimientoRaw"), Comparator.nullsLast(Comparator.naturalOrder())));

      String vista = "otras".equals(ctx.queryParam("vista")) ? "otras" : "asignar";

      // filtros de la barra: ?q=texto&categoria=Alimentos&vencimiento=vencidas&estado=Entregada
      String q = textoParam(ctx, "q");
      String categoria = textoParam(ctx, "categoria");
      String vencimiento = textoParam(ctx, "vencimiento");
      String estado = textoParam(ctx, "estado");

      List<Map<String, Object>> pendientesFiltradas = filtrar(pendientes, q, categoria, vencimiento, "");
      List<Map<String, Object>> otrasFiltradas = filtrar(otras, q, categoria, "", estado);

      // las opciones de los desplegables salen de lo que hay en la vista actual
      List<Map<String, Object>> enPantalla = vista.equals("asignar") ? pendientes : otras;
      modelo.put("q", q);
      modelo.put("opcionesCategoria", opciones(categoriasDe(enPantalla), categoria));
      modelo.put("opcionesVencimiento", opciones(OPCIONES_VENCIMIENTO, vencimiento));
      modelo.put("opcionesEstado", opciones(estadosDe(otras), estado));
      modelo.put("hayFiltros", !(q.isEmpty() && categoria.isEmpty() && vencimiento.isEmpty() && estado.isEmpty()));

      // se muestran de a 10: solo se recorta la lista de la vista que se está viendo
      String consulta = conservar(vista, q, categoria, vencimiento, estado);
      int pagina = numeroParam(ctx, "pagina");

      List<Map<String, Object>> pendientesPagina = pendientesFiltradas;
      List<Map<String, Object>> otrasPagina = otrasFiltradas;

      if (vista.equals("asignar")) {
        pendientesPagina = paginar(pendientesFiltradas, pagina, consulta, modelo);
      } else {
        otrasPagina = paginar(otrasFiltradas, pagina, consulta, modelo);
      }

      // el pie ("Mostrando 1–10 de 23" y los botones) aparece si hay varias páginas o hay filtros
      modelo.put("mostrarPie", Boolean.TRUE.equals(modelo.get("hayPaginas")) || Boolean.TRUE.equals(modelo.get("hayFiltros")));

      // solo las vigentes pueden asignarse: se fija si el matchmaking ya les propuso entidades
      // (solo de las 10 que se ven, así no se consulta una por cada donación)
      if (vista.equals("asignar")) {
        for (Map<String, Object> f : pendientesPagina) {
          boolean vigente = !Boolean.TRUE.equals(f.get("pasadaDeFecha"));
          f.put("procesada", vigente && tieneEntidadesPropuestas((Long) f.get("id")));
        }
      }

      modelo.put("donacionesPendientes", pendientesPagina);
      modelo.put("donacionesOtras", otrasPagina);
      modelo.put("totalFiltradas", vista.equals("asignar") ? pendientesFiltradas.size() : otrasFiltradas.size());

      modelo.put("vistaAsignar", vista.equals("asignar"));
      modelo.put("vistaOtras", vista.equals("otras"));
      modelo.put("cantidadPendientes",pendientes.size());
      modelo.put("cantidadOtras", otras.size());

      // panel de la derecha: ?abierta=ID&modo=detalle|asignar
      if (vista.equals("asignar") && ctx.queryParam("abierta") != null) {
        cargarPanel(modelo, ctx.queryParam("abierta"), "asignar".equals(ctx.queryParam("modo")),
            pendientes);
      }

    } catch (Exception e) {

      modelo.put("error", "No se pudo conectar con el servicio de Donaciones.");
    }

    ctx.render("admin/donaciones.hbs", modelo);
  }

  // ----- paginación -----

  private static final int POR_PAGINA = 10;

  // el número de página pedido (1 si no vino o no es un número)
  private int numeroParam(Context ctx, String nombre) {
    try {
      return Integer.parseInt(ctx.queryParam(nombre));
    } catch (NumberFormatException e) {
      return 1;
    }
  }

  // la parte de la URL que conserva la vista y los filtros, para los links de la página
  private String conservar(String vista, String q, String categoria, String vencimiento, String estado) {
    StringBuilder url = new StringBuilder("?vista=" + vista);
    agregarParam(url, "q", q);
    agregarParam(url, "categoria", categoria);
    agregarParam(url, "vencimiento", vencimiento);
    agregarParam(url, "estado", estado);
    return url.toString();
  }

  private void agregarParam(StringBuilder url, String nombre, String valor) {
    if (!valor.isEmpty()) {
      url.append('&').append(nombre).append('=').append(URLEncoder.encode(valor, StandardCharsets.UTF_8));
    }
  }

  // se queda con las filas de la página pedida y deja en el modelo lo que necesita la plantilla
  private List<Map<String, Object>> paginar(List<Map<String, Object>> filas, int pagina,
                                            String consulta, Map<String, Object> modelo) {
    int total = filas.size();
    int totalPaginas = Math.max(1, (int) Math.ceil(total / (double) POR_PAGINA));
    int actual = Math.min(Math.max(pagina, 1), totalPaginas);
    int desde = (actual - 1) * POR_PAGINA;
    int hasta = Math.min(desde + POR_PAGINA, total);

    modelo.put("hayPaginas", totalPaginas > 1);
    modelo.put("pagina", actual);
    modelo.put("totalPaginas", totalPaginas);
    modelo.put("desde", total == 0 ? 0 : desde + 1);
    modelo.put("hasta", hasta);
    modelo.put("urlAnterior", actual > 1 ? "/admin/donaciones" + consulta + "&pagina=" + (actual - 1) : null);
    modelo.put("urlSiguiente", actual < totalPaginas ? "/admin/donaciones" + consulta + "&pagina=" + (actual + 1) : null);
    // para que "abrir una donación" no lo mande de nuevo a la primera página
    modelo.put("consulta", actual > 1 ? consulta + "&pagina=" + actual : consulta);

    return new ArrayList<>(filas.subList(desde, hasta));
  }

  // ----- filtros de la lista -----

  // opciones fijas del filtro de vencimiento (valor -> texto que se ve)
  private static final Map<String, String> OPCIONES_VENCIMIENTO = new LinkedHashMap<>();

  static {
    OPCIONES_VENCIMIENTO.put("vencidas", "Vencidas");
    OPCIONES_VENCIMIENTO.put("semana", "Vencen esta semana");
    OPCIONES_VENCIMIENTO.put("despues", "Más adelante");
    OPCIONES_VENCIMIENTO.put("sinfecha", "Sin fecha");
  }

  // el parámetro de la URL sin espacios; "" si no vino
  private String textoParam(Context ctx, String nombre) {
    String valor = ctx.queryParam(nombre);
    return valor == null ? "" : valor.trim();
  }

  // deja solo las filas que cumplen todos los filtros que se pidieron ("" = sin filtro)
  private List<Map<String, Object>> filtrar(List<Map<String, Object>> filas, String q,
                                            String categoria, String vencimiento, String estado) {
    String buscado = sinTildes(q);
    List<Map<String, Object>> resultado = new ArrayList<>();

    for (Map<String, Object> f : filas) {
      if (!buscado.isEmpty() && !coincideTexto(f, buscado)) continue;
      if (!categoria.isEmpty() && !categoria.equals(f.get("categoria"))) continue;
      if (!estado.isEmpty() && !estado.equals(f.get("estado"))) continue;
      if (!vencimiento.isEmpty() && !cumpleVencimiento(f, vencimiento)) continue;
      resultado.add(f);
    }
    return resultado;
  }

  // el texto buscado aparece en el bien, la descripción, el donante o la entidad
  private boolean coincideTexto(Map<String, Object> fila, String buscado) {
    for (String campo : List.of("bien", "descripcion", "donante", "entidad")) {
      Object valor = fila.get(campo);
      if (valor != null && sinTildes(valor.toString()).contains(buscado)) {
        return true;
      }
    }
    return false;
  }

  // "Depósito" y "deposito" son lo mismo al buscar
  private String sinTildes(String texto) {
    return Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "")
        .toLowerCase();
  }

  private boolean cumpleVencimiento(Map<String, Object> fila, String filtro) {
    String fecha = (String) fila.get("vencimientoRaw");
    boolean pasada = Boolean.TRUE.equals(fila.get("pasadaDeFecha"));
    LocalDate limite = LocalDate.now().plusDays(7);

    try {
      return switch (filtro) {
        case "vencidas" -> pasada;
        case "sinfecha" -> fecha == null;
        case "semana" -> fecha != null && !pasada && !LocalDate.parse(fecha).isAfter(limite);
        case "despues" -> fecha != null && LocalDate.parse(fecha).isAfter(limite);
        default -> true;
      };
    } catch (DateTimeParseException e) {
      return false;
    }
  }

  // categorías que hay en la lista, ordenadas (el desplegable crece solo)
  private Map<String, String> categoriasDe(List<Map<String, Object>> filas) {
    Map<String, String> categorias = new TreeMap<>();
    for (Map<String, Object> f : filas) {
      String categoria = (String) f.get("categoria");
      categorias.put(categoria, categoria);
    }
    return categorias;
  }

  // estados que hay entre las donaciones que ya no están en depósito
  private Map<String, String> estadosDe(List<Map<String, Object>> filas) {
    Map<String, String> estados = new TreeMap<>();
    for (Map<String, Object> f : filas) {
      String estado = (String) f.get("estado");
      estados.put(estado, estado);
    }
    return estados;
  }

  // arma las opciones de un desplegable y marca la elegida
  private List<Map<String, Object>> opciones(Map<String, String> valoresYTextos, String elegido) {
    List<Map<String, Object>> lista = new ArrayList<>();
    for (Map.Entry<String, String> e : valoresYTextos.entrySet()) {
      Map<String, Object> opcion = new HashMap<>();
      opcion.put("valor", e.getKey());
      opcion.put("texto", e.getValue());
      opcion.put("elegida", e.getKey().equals(elegido));
      lista.add(opcion);
    }
    return lista;
  }

  // arma lo que muestra el panel de una donación: sus datos (modo detalle)
  // o el ranking de entidades (modo asignar)
  private void cargarPanel(Map<String, Object> modelo, String abierta, boolean modoAsignar,
                           List<Map<String, Object>> pendientes) throws Exception {
    Long segmentadaId;
    try {
      segmentadaId = Long.parseLong(abierta);
    } catch (NumberFormatException e) {
      return;
    }

    Map<String, Object> seleccion = pendientes.stream()
        .filter(f -> segmentadaId.equals(f.get("id")))
        .findFirst()
        .orElse(null);

    // solo se abre el panel de donaciones que siguen en depósito
    if (seleccion == null) {
      return;
    }

    seleccion.put("elegida", true);
    modelo.put("seleccion", seleccion);
    modelo.put("modoAsignar", modoAsignar);
    modelo.put("modoDetalle", !modoAsignar);

    if (modoAsignar) {
      cargarRanking(modelo, segmentadaId, seleccion);
    }
  }

  // true si el matchmaking ya corrió para esa donación (hay rankings guardados)
  private boolean tieneEntidadesPropuestas(Long segmentadaId) {
    try {
      RankingDTO ranking = gestionDonaciones.obtenerRanking(segmentadaId);
      return ranking != null && !ranking.getPorAlgoritmo().isEmpty();
    } catch (Exception e) {
      return false;
    }
  }

  // la usa el botón "Asignar" del ranking: la entidad viene en el formulario
  public void asignarDonacion(Context ctx) {
    Long segmentadaId = Long.parseLong(ctx.pathParam("id"));
    String token = ctx.cookie("session");

    try {
      Long entidadId = Long.parseLong(ctx.formParam("entidadId"));

      if (gestionDonaciones.asignarDonacionManualmente(segmentadaId, entidadId)) {
        boolean enviada = enviarALogistica(token, segmentadaId, entidadId);
        ctx.redirect("/admin/donaciones?asignada=" + segmentadaId +
            (enviada ? "" : "&logistica=error"));
        return;
      }

    } catch (Exception e) {
      System.err.println("Error asignando la donación " + segmentadaId + ": " + e.getMessage());
    }
    ctx.redirect("/admin/donaciones?abierta=" + segmentadaId + "&modo=asignar&error=asignacion");
  }

  private boolean enviarALogistica(String token, Long segmentadaId, Long entidadId) {
    try {
      return clientPlanificacion.enviarDonacion(armarDonacion(token, segmentadaId, entidadId));
    } catch (Exception e) {
      System.err.println("Donación " + segmentadaId + " asignada pero no enviada a logística: "
          + e.getMessage());
      return false;
    }
  }

  private DonacionAPlanificar armarDonacion(String token, Long segmentadaId, Long entidadId) {
    for (DonacionDto donacion : donaciones.listarDonaciones(token)) {
      for (SegmentadaDTO s : donacion.getSegmentadas()) {
        if (!segmentadaId.equals(s.getId())) continue;                 // ASUMO getId()

        EntidadDTO entidad = gestionDonaciones.listarEntidades().stream()
            .filter(e -> entidadId.equals(e.getId()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Entidad inexistente: " + entidadId));

        return DonacionAPlanificar.newBuilder()
            .setDonacionId(segmentadaId)
            .setBeneficiarioId(entidadId)
            .setDireccion(entidad.getDireccion())
            .setFechaVencimiento(s.getVencimiento() == null
                ? "" : s.getVencimiento().toString())
            .setCantidad(s.getCantidad().doubleValue())
            .setUnidadMedida(String.valueOf(s.getUnidad()))
            .setUso(String.valueOf(s.getEstadoUso()))
            .build();
      }
    }
    throw new IllegalStateException("Segmentada inexistente: " + segmentadaId);
  }

  public void marcarVencidas(Context ctx) {
    List<String> ids = ctx.formParams("donaciones");

    if (ids.isEmpty()) {
      ctx.redirect("/admin/donaciones?error=sinSeleccion");
      return;
    }

    int vencidas = 0;
    int noVencidas = 0;

    for (String id : ids) {
      try {
        if (gestionDonaciones.marcarVencida(Long.parseLong(id))) {
          vencidas++;
        } else {
          noVencidas++;
        }
      } catch (Exception e) {
        System.err.println("Error venciendo la donación " + id + ": " + e.getMessage());
        noVencidas++;
      }
    }

    ctx.redirect("/admin/donaciones?vencidas=" + vencidas + "&noVencidas=" + noVencidas);


  }

  public void mostrarNuevaDonacion(Context ctx) {
    Map<String, Object> modelo = new HashMap<>();
    modelo.put("error", ctx.queryParam("error"));

    // ?donanteId=ID (desde la ficha de un donante en Usuarios) deja ese donante ya elegido.
    // Los demás se buscan escribiendo, así la página no carga a todos los donantes.
    String elegido = ctx.queryParam("donanteId");
    if (elegido != null && elegido.matches("[0-9]+")) {
      try {
        var donante = gestionDonaciones.donantePorId(Long.parseLong(elegido));
        if (donante != null) {
          modelo.put("donanteId", donante.getId());
          modelo.put("donanteNombre", donante.getNombreIdentificador());
        }
      } catch (Exception e) {
        modelo.put("error", "No se pudo cargar el donante elegido.");
      }
    }

    ctx.render("admin/nueva-donacion.hbs", modelo);
  }

  // Buscador de donantes del formulario "Registrar donación": hasta 10 coincidencias por nombre o mail
  public void buscarDonantes(Context ctx) {
    String texto = ctx.queryParam("q") == null ? "" : ctx.queryParam("q").trim();
    if (texto.length() < 2) {
      ctx.json(List.of());
      return;
    }
    try {
      List<Map<String, Object>> resultados = new ArrayList<>();
      for (var donante : gestionDonaciones.buscarDonantes(texto, 10)) {
        Map<String, Object> d = new HashMap<>();
        d.put("id", donante.getId());
        d.put("nombre", donante.getNombreIdentificador());
        d.put("mail", donante.getMail());
        resultados.add(d);
      }
      ctx.json(resultados);
    } catch (Exception e) {
      ctx.status(502).json(Map.of("error", "No se pudo buscar donantes"));
    }
  }

  public void registrarDonacion(Context ctx) {
    Long donanteId;

    try {
      donanteId = Long.parseLong(ctx.formParam("donanteId"));
    } catch (Exception e) {
      volverAlFormulario(ctx, "Elegir el donante de la donacion");
      return;
    }

    Map<Integer, Map<String, String>> articulos = new TreeMap<>();

    for (Map.Entry<String, List<String>> campo : ctx.formParamMap().entrySet()) {

      String nombre = campo.getKey();

      if (!nombre.startsWith("articulos[") || !nombre.endsWith("]") || campo.getValue().isEmpty()) {
        continue;
      }

      String resto = nombre.substring("articulos[".length(), nombre.length() - 1);

      int separador = resto.indexOf("][");
      if (separador == -1) {
        continue;
      }

      int indice;

      try {
        indice = Integer.parseInt(resto.substring(0, separador));
      } catch (NumberFormatException e) {
        continue;
      }

      String nombreCampo = resto.substring(separador + 2);

      articulos.computeIfAbsent(indice, i -> new HashMap<>())
          .put(nombreCampo, campo.getValue().get(0));

      }

      if (articulos.isEmpty()) {
        volverAlFormulario(ctx, "Carga al menos un articulo");
        return;
      }

      Long donacionId;
      try {
        donacionId = gestionDonaciones.crearDonacion(
            donanteId, ctx.formParam("descripcionGeneral"), new ArrayList<>(articulos.values()));

      } catch (Exception e) {
        System.err.println("Error registrando la donacion: " + e.getMessage());
        volverAlFormulario(ctx, e.getMessage());
        return;
      }


      ctx.redirect("/admin/donaciones?registrada=" + donacionId);


  }

  private void volverAlFormulario(Context ctx, String mensaje) {
    ctx.redirect("/admin/donaciones/nueva?error=" + URLEncoder.encode(mensaje, StandardCharsets.UTF_8));
  }


  private void cargarRanking(Map<String, Object> modelo, Long segmentadaId,
                             Map<String, Object> seleccion) throws Exception {

    if(Boolean.TRUE.equals(seleccion.get("pasadaDeFecha"))) {
      return;
    }

    BigDecimal cantidad = (BigDecimal) seleccion.get("cantidadRaw");
    String unidad = (String) seleccion.get("unidadRaw");

    RankingDTO ranking;

    try{
      ranking = gestionDonaciones.obtenerRanking(segmentadaId);
    }catch(Exception e){
      modelo.put("error","No se pudo obtener ranking: " + e.getMessage());
      return;
    }

    if(ranking == null){
      return;
    }

    modelo.put("huboCoincidencias", ranking.isHuboCoincidencias());

    modelo.put("algoritmos", rankingPorAlgoritmo(ranking, segmentadaId, cantidad, unidad));

    // Si los algoritmos coinciden, se muestra una sola lista: las entidades en común,
    // con su posición en cada algoritmo. Si no, se muestran los dos rankings.
    if(ranking.isHuboCoincidencias()){
      List<Map<String,Object>> coincidencias = conPosicion(ranking.getPropuestas(), false, cantidad, unidad);

      for(Map<String,Object> m: coincidencias) {
        m.put("segmentadaId", segmentadaId);
        m.put("posiciones", posiciones(ranking.getPorAlgoritmo(), (Long) m.get("id")));
      }

      modelo.put("coincidencias", coincidencias);

    }

  }

  //un ranking completo por cada algoritmo (se muestran cuando no hay coincidencias)
  private List<Map<String, Object>> rankingPorAlgoritmo(RankingDTO ranking, Long segmentadaId,
                                                        BigDecimal cantidad, String unidad) {

    List<Map<String, Object>> algoritmos = new ArrayList<>();

    for(Map.Entry<String, List<EntidadDTO>> entrada : ranking.getPorAlgoritmo().entrySet()) {

      boolean subatendidos = "SUBATENDIDOS".equals(entrada.getKey());

      List<Map<String, Object>> entidades = conPosicion(entrada.getValue(), subatendidos, cantidad, unidad);

      for(Map<String, Object> m : entidades) {
        m.put("segmentadaId", segmentadaId);
      }

      Map<String, Object> algoritmo = new HashMap<>();

      algoritmo.put("nombre", Formato.algoritmo(entrada.getKey()));
      algoritmo.put("cantidad", entrada.getValue().size());
      algoritmo.put("entidades", entidades);
      algoritmos.add(algoritmo);

    }
    return algoritmos;
  }

  //posición de la entidad en cada algoritmo: "Compatibilidad #1 · Sub-atendidos #2"

  private String posiciones(Map<String, List<EntidadDTO>> porAlgoritmo, Long entidadId){

    List<String> partes = new ArrayList<>();

    for(Map.Entry<String, List<EntidadDTO>> entrada: porAlgoritmo.entrySet()) {

      List<EntidadDTO> lista = entrada.getValue();

      for(int i = 0; i < lista.size(); i++){
        if (entidadId.equals(lista.get(i).getId())) {
          partes.add(Formato.algoritmo(entrada.getKey()) + " #" + (i+1));
        }

      }

    }

    return String.join(" · ", partes);

  }


  private List<Map<String, Object>> conPosicion(List<EntidadDTO> entidades, boolean subatendidos, BigDecimal cantidadDDonada, String unidadDonada) {

    List<Map<String, Object>> lista = new ArrayList<>();

    for (int i = 0; i < entidades.size(); i++) {
      EntidadDTO e = entidades.get(i);
      Map<String, Object> m = new HashMap<>();
      m.put("posicion", i + 1);
      m.put("id", e.getId());
      m.put("razonSocial", e.getRazonSocial());
      m.put("tipo", Formato.texto(e.getTipo()));
      m.put("direccion", e.getDireccion());
      m.put("telefono", e.getTelefono() == null || e.getTelefono().isBlank() ? "—" : e.getTelefono());
      m.put("mails", e.getMailsList() == null || e.getMailsList().isEmpty() ? "—" : String.join(", ", e.getMailsList()));

      boolean necesita = e.getNecesita() != null && !e.getNecesita().isBlank() && ! "0".equals(e.getNecesita());

      m.put("necesita",necesita ? Formato.cantidad(new BigDecimal(e.getNecesita()), e.getUnidad()) : "No lo pidio");

      m.put("recibidas",e.getDonacionesTrimestre());

      m.put("porque", subatendidos ? motivoSubantendidos(e) : motivoCompatibilidad(e,cantidadDDonada,unidadDonada));

      lista.add(m);
    }
    return lista;
  }

  private String motivoSubantendidos(EntidadDTO e) {
    int n = e.getDonacionesTrimestre();
    return "Recibio " + n + (n == 1 ? " donacion" : " donaciones") + " en 3 meses";

  }

  private String motivoCompatibilidad(EntidadDTO entidad, BigDecimal donada, String unidad) {

    if(entidad.getNecesita() == null || entidad.getNecesita().isBlank() || "0".equals(entidad.getNecesita())) {
      return "No pidio este bien";
    }

    BigDecimal aprovecha = new BigDecimal(entidad.getNecesita()).min(donada);

    return "Aprovecha " + Formato.cantidad(aprovecha, unidad) + " de " + Formato.cantidad(donada,unidad);

  }

  //si la fecha de vencimiento ya paso

  private boolean estaPasadaDeFecha(String vencimientoIso){
    if(vencimientoIso == null || vencimientoIso.isBlank()) return false;

    try {
      return LocalDate.parse(vencimientoIso).isBefore(LocalDate.now());
    }catch (DateTimeParseException e){
      return false;
    }
  }

  private Map<String, Object> fila(DonacionDto donacion, SegmentadaDTO s, Map<Long, String> nombresEntidades) {
    Map<String, Object> f = new HashMap<>();
    f.put("id", s.getId());
    f.put("descripcion", donacion.getDescripcionGeneral());
    f.put("bien", Formato.texto(s.getSubcategoria()));
    f.put("categoria", Formato.texto(s.getCategoria()));
    // solo los bienes en los que el estado importa (mobiliario, ropa) tienen estado de uso
    f.put("uso", s.getEstadoUso() == null || s.getEstadoUso().isBlank() ? null : Formato.texto(s.getEstadoUso()));
    f.put("donante", donacion.getDonanteNombre() == null || donacion.getDonanteNombre().isBlank()
        ? "—" : donacion.getDonanteNombre());
    f.put("recepcion", Formato.fecha(donacion.getFechaRecepcion()));
    f.put("donacionId", donacion.getId());
    f.put("cantidad", Formato.cantidad(s.getCantidad(), s.getUnidad()));
    f.put("vencimiento", Formato.fecha(s.getVencimiento()));
    f.put("vencimientoRaw",s.getVencimiento() == null || s.getVencimiento().isBlank() ? null : s.getVencimiento());
    f.put("pasadaDeFecha",estaPasadaDeFecha(s.getVencimiento()));
    f.put("entidad", s.getEntidadAsignadaId() == null ? "—"
        : nombresEntidades.getOrDefault(s.getEntidadAsignadaId(), "—"));
    f.put("estado", s.getEstado());
    f.put("badge", Formato.badge(s.getEstado()));
    f.put("cantidadRaw", s.getCantidad());
    f.put("unidadRaw", s.getUnidad());
    return f;
  }

}


