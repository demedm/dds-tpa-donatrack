package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientGestionDonacionesImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientNecesidadImplementation;
import ar.edu.utn.frba.dds.dto.DonanteDTO;
import ar.edu.utn.frba.dds.dto.SubcategoriaDTO;
import ar.edu.utn.frba.dds.server.Server;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

// Pantalla "Registrar donación" del administrador: un donante, una descripción general y uno o
// más artículos. Valida antes de enviar y, si algo está mal, vuelve a mostrar el formulario con
// lo que se había cargado y los errores, sin perder nada.
public class RegistroDonacionController {

  private static final int MAX_ARTICULOS = 30;
  private static final int MAX_DESCRIPCION = 200;
  private static final BigDecimal MAX_CANTIDAD = new BigDecimal("100000");

  // categorías que se ofrecen, en este orden y con su nombre en pantalla
  private static final Map<String, String> CATEGORIAS = new LinkedHashMap<>();
  // las que no vencen se registran con estado de uso (nuevo/usado); el resto, con vencimiento
  private static final Set<String> CON_ESTADO_DE_USO =
      Set.of("MOBILIARIO", "VESTIMENTA", "ELECTRODOMESTICOS");

  static {
    CATEGORIAS.put("ALIMENTOS_PERECEDEROS", "Alimentos perecederos");
    CATEGORIAS.put("ALIMENTOS_NO_PERECEDEROS", "Alimentos no perecederos");
    CATEGORIAS.put("VESTIMENTA", "Vestimenta");
    CATEGORIAS.put("MOBILIARIO", "Mobiliario");
    CATEGORIAS.put("ELECTRODOMESTICOS", "Electrodomésticos");
  }

  private final GrpcClientGestionDonacionesImplementation gestionDonaciones =
      Server.getGestionDonaciones();
  private final GrpcClientNecesidadImplementation necesidades = Server.getClientNecesidad();
  private final ObjectMapper json = new ObjectMapper();

  // ----- GET /admin/donaciones/nueva -----
  public void mostrar(Context ctx) {
    Map<String, Object> modelo = new HashMap<>();
    modelo.put("error", ctx.queryParam("error"));

    // después de "Guardar y cargar otra": aviso de la anterior y el mismo donante ya elegido
    String registrada = ctx.queryParam("registrada");
    if (registrada != null && registrada.matches("[0-9]+")) {
      modelo.put("registrada", registrada);
    }

    String elegido = ctx.queryParam("donanteId");
    if (elegido != null && elegido.matches("[0-9]+")) {
      ponerDonante(modelo, Long.parseLong(elegido));
    }

    cargarCatalogo(modelo);
    ctx.render("admin/nueva-donacion.hbs", modelo);
  }

  // ----- POST /admin/donaciones -----
  public void registrar(Context ctx) {
    String descripcionGeneral = recortar(ctx.formParam("descripcionGeneral"));
    String donanteTexto = recortar(ctx.formParam("donanteId"));
    List<Map<String, String>> articulos = leerArticulos(ctx);

    List<String> errores = new ArrayList<>();
    Long donanteId = null;

    if (donanteTexto.matches("[0-9]+")) {
      donanteId = Long.parseLong(donanteTexto);
    } else {
      errores.add("Elegí un donante de la lista.");
    }
    if (descripcionGeneral.length() > MAX_DESCRIPCION) {
      errores.add("La descripción general admite hasta " + MAX_DESCRIPCION + " caracteres.");
    }
    if (articulos.isEmpty()) {
      errores.add("Cargá al menos un artículo.");
    }
    if (articulos.size() > MAX_ARTICULOS) {
      errores.add("Una donación puede tener hasta " + MAX_ARTICULOS + " artículos.");
    }

    Map<String, List<SubcategoriaDTO>> catalogo = catalogo();
    for (int i = 0; i < articulos.size(); i++) {
      validar(i + 1, articulos.get(i), catalogo, errores);
    }

    if (errores.isEmpty()) {
      try {
        Long id = gestionDonaciones.crearDonacion(donanteId, descripcionGeneral, articulos);
        String destino = ctx.formParam("otra") != null
            ? "/admin/donaciones/nueva?donanteId=" + donanteId + "&registrada=" + id
            : "/admin/donaciones?registrada=" + id;
        ctx.redirect(destino);
        return;
      } catch (Exception e) {
        System.err.println("Error registrando la donación: " + e.getMessage());
        errores.add(mensajeParaElUsuario(e));
      }
    }

    // algo falló: se vuelve a mostrar el formulario con lo que cargó la persona
    Map<String, Object> modelo = new HashMap<>();
    modelo.put("errores", errores);
    if (donanteId != null) {
      ponerDonante(modelo, donanteId);
    }
    cargarCatalogo(modelo);
    Map<String, Object> previos = new HashMap<>();
    previos.put("descripcionGeneral", descripcionGeneral);
    previos.put("articulos", articulos);
    modelo.put("previosJson", aJson(previos));
    modelo.put("descripcionGeneral", descripcionGeneral);

    ctx.status(400);
    ctx.render("admin/nueva-donacion.hbs", modelo);
  }

  // ----- reglas (el servidor las vuelve a controlar: esto evita perder lo cargado) -----
  private void validar(int numero, Map<String, String> a,
                       Map<String, List<SubcategoriaDTO>> catalogo, List<String> errores) {
    String p = "Artículo " + numero + ": ";
    String categoria = a.get("categoria");

    if (!CATEGORIAS.containsKey(categoria) || !catalogo.containsKey(categoria)) {
      errores.add(p + "elegí una categoría.");
      return;
    }

    SubcategoriaDTO sub = buscar(catalogo.get(categoria), a.get("subcategoria"));
    if (sub == null) {
      errores.add(p + "elegí una subcategoría de la lista.");
    } else {
      // la unidad la define el catálogo, no la persona
      a.put("subcategoria", sub.getNombre());
      a.put("unidad", sub.getUnidad());
    }

    BigDecimal cantidad = numero(a.get("cantidad"));
    if (cantidad == null || cantidad.signum() <= 0) {
      errores.add(p + "la cantidad tiene que ser un número mayor a 0.");
    } else if (cantidad.compareTo(MAX_CANTIDAD) > 0) {
      errores.add(p + "la cantidad no puede superar 100.000.");
    } else if (cantidad.stripTrailingZeros().scale() > 2) {
      errores.add(p + "la cantidad admite hasta 2 decimales.");
    } else if (sub != null && "UNIDADES".equals(sub.getUnidad())
        && cantidad.stripTrailingZeros().scale() > 0) {
      errores.add(p + "las unidades se cuentan en números enteros.");
    }

    if (CON_ESTADO_DE_USO.contains(categoria)) {
      if (!Set.of("NUEVO", "USADO").contains(a.get("estadoUso"))) {
        errores.add(p + "indicá si está nuevo o usado.");
      }
      a.put("fechaVencimiento", "");
    } else {
      String vence = a.get("fechaVencimiento");
      if (vence.isEmpty()) {
        errores.add(p + "falta la fecha de vencimiento.");
      } else {
        try {
          if (LocalDate.parse(vence).isBefore(LocalDate.now())) {
            errores.add(p + "la fecha de vencimiento ya pasó: no se puede registrar un bien vencido.");
          }
        } catch (DateTimeParseException e) {
          errores.add(p + "la fecha de vencimiento no es válida.");
        }
      }
      a.put("estadoUso", "");
    }

    String descripcion = a.get("descripcion");
    if (descripcion.isEmpty()) {
      errores.add(p + "falta la descripción.");
    } else if (descripcion.length() > MAX_DESCRIPCION) {
      errores.add(p + "la descripción admite hasta " + MAX_DESCRIPCION + " caracteres.");
    }
  }

  // ----- lectura del formulario -----
  // los campos llegan como articulos[0][categoria], articulos[1][cantidad], ...
  private List<Map<String, String>> leerArticulos(Context ctx) {
    Map<Integer, Map<String, String>> porIndice = new TreeMap<>();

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
      porIndice.computeIfAbsent(indice, i -> new HashMap<>())
          .put(resto.substring(separador + 2), recortar(campo.getValue().get(0)));
    }

    List<Map<String, String>> articulos = new ArrayList<>();
    for (Map<String, String> a : porIndice.values()) {
      for (String clave : List.of("categoria", "subcategoria", "unidad", "cantidad",
          "fechaVencimiento", "estadoUso", "descripcion")) {
        a.putIfAbsent(clave, "");
      }
      articulos.add(a);
    }
    return articulos;
  }

  // ----- catálogo -----
  // categoría -> subcategorías con su unidad
  private Map<String, List<SubcategoriaDTO>> catalogo() {
    Map<String, List<SubcategoriaDTO>> catalogo = new LinkedHashMap<>();
    for (String categoria : CATEGORIAS.keySet()) {
      List<SubcategoriaDTO> subs = necesidades.obtenerSubcategorias(categoria);
      if (subs != null && !subs.isEmpty()) {
        catalogo.put(categoria, subs);
      }
    }
    return catalogo;
  }

  // lo que usa el script de la pantalla para armar los desplegables y mostrar solo los campos
  // que corresponden
  private void cargarCatalogo(Map<String, Object> modelo) {
    List<Map<String, Object>> categorias = new ArrayList<>();
    for (Map.Entry<String, List<SubcategoriaDTO>> e : catalogo().entrySet()) {
      List<Map<String, String>> subs = new ArrayList<>();
      for (SubcategoriaDTO s : e.getValue()) {
        subs.add(Map.of("nombre", s.getNombre(), "unidad", s.getUnidad()));
      }
      Map<String, Object> categoria = new LinkedHashMap<>();
      categoria.put("clave", e.getKey());
      categoria.put("nombre", CATEGORIAS.get(e.getKey()));
      categoria.put("conEstado", CON_ESTADO_DE_USO.contains(e.getKey()));
      categoria.put("subcategorias", subs);
      categorias.add(categoria);
    }
    modelo.put("catalogoJson", aJson(categorias));
    modelo.put("hayCatalogo", !categorias.isEmpty());
  }

  private void ponerDonante(Map<String, Object> modelo, Long id) {
    try {
      DonanteDTO donante = gestionDonaciones.donantePorId(id);
      if (donante != null) {
        modelo.put("donanteId", donante.getId());
        modelo.put("donanteNombre", donante.getNombreIdentificador());
      }
    } catch (Exception e) {
      System.err.println("No se pudo cargar el donante " + id + ": " + e.getMessage());
    }
  }

  // ----- utilidades -----
  private SubcategoriaDTO buscar(List<SubcategoriaDTO> subs, String nombre) {
    for (SubcategoriaDTO s : subs) {
      if (s.getNombre().equalsIgnoreCase(nombre)) {
        return s;
      }
    }
    return null;
  }

  private BigDecimal numero(String texto) {
    try {
      return texto == null || texto.isEmpty() ? null : new BigDecimal(texto.replace(',', '.'));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private String recortar(String texto) {
    return texto == null ? "" : texto.trim();
  }

  // los mensajes del servidor ya están escritos para la persona; los errores de conexión no
  private String mensajeParaElUsuario(Exception e) {
    String mensaje = e.getMessage() == null ? "" : e.getMessage();
    if (mensaje.startsWith("sin conexion") || mensaje.isBlank()) {
      return "No se pudo registrar la donación porque no hay conexión con el servicio de donaciones. "
          + "Probá de nuevo en unos minutos.";
    }
    return mensaje;
  }

  // JSON para incrustar dentro de un <script>: se escapa "<" para que no pueda cerrarlo
  private String aJson(Object datos) {
    try {
      return json.writeValueAsString(datos).replace("<", "\\u003c");
    } catch (JsonProcessingException e) {
      return "null";
    }
  }
}
