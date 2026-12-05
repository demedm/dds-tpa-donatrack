package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientAuthImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientRegistroImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientUsuarioImplementation;
import ar.edu.utn.frba.dds.dto.CambioContraseniaDto;
import ar.edu.utn.frba.dds.dto.ModificarDatosDto;
import ar.edu.utn.frba.dds.dto.UsuarioLogueado;
import ar.edu.utn.frba.dds.grpc.CambioContraseniaResponse;
import ar.edu.utn.frba.dds.grpc.DatosUsuarioResponse;
import ar.edu.utn.frba.dds.grpc.ModificarDatosUsuarioResponse;
import ar.edu.utn.frba.dds.repositorios.JwtRepositorio;
import ar.edu.utn.frba.dds.server.Server;
import ar.edu.utn.frba.dds.session.Rol;
import com.authServicegrpc.grpc.LoginResponse;
import com.registroServicegrpc.grpc.RegistroResponse;
import io.grpc.StatusRuntimeException;
import io.javalin.http.Context;
import org.jetbrains.annotations.NotNull;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class SessionController {
  private final GrpcClientUsuarioImplementation clientUsuario = Server.getClientUsuario();
  private final GrpcClientAuthImplementation clientAuth = Server.getClientAuth();

  public void show(Context context) {
    if (context.sessionAttribute("user_id") != null) {
      context.redirect("/");
    }

    Map<String, Object> modelo = new HashMap<>();
    if ("true".equals(context.queryParam("error"))) {
      modelo.put("error", "usuario o contraseña invalidas");
    }

    String nombreRecordado = context.cookie("recordar_nombre");
    if (nombreRecordado != null) {
      modelo.put("recordar_nombre", nombreRecordado);
    }

    context.render("login.hbs", modelo);
  }

  public void login(Context ctx) {
    Map<String, Object> modelo = new HashMap<>();
    if ("exitoso".equals(ctx.queryParam("registro"))) {
      modelo.put("exito", "Tu cuenta fue creada correctamente. Ya podés iniciar sesión.");
    }

    if (ctx.sessionAttribute("user_id") != null) {
      ctx.redirect("/");
      return;
    }

    String nombreRecordado = ctx.cookie("recordarNombre");
    if (nombreRecordado != null) {
      modelo.put("recordarNombre", nombreRecordado);
    }

    modelo.put("sesionIniciada", ctx.sessionAttribute("user_id") != null);
    ctx.render("public/login.hbs", modelo);
  }

  public void logout(Context ctx) {
    ctx.header("Set-Cookie", "session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
    ctx.redirect("/");
  }

  public void create(Context ctx) {
    String mail = ctx.formParam("email");
    String password = ctx.formParam("password");
    try {
      // segun lo que responda el modulo de donaciones se rechaza el inicio de sesion
      LoginResponse response = clientAuth.autenticarUsuario(mail, password);

      if (response.getExito()) {
        // setteo del token jwt para la sesion
        ctx.header("Set-Cookie", "session=" + response.getToken() +
            "; Path=/; HttpOnly; SameSite=Lax");

        UsuarioLogueado usuario = JwtRepositorio.Instance.obtenerUsuario(response.getToken());
        ctx.attribute("usuarioLogueado", usuario);
        ctx.status(200);
      } else {
        // CAMBIAR ctx.render POR:
        System.err.println(response.getMensaje());
        ctx.redirect("/login?error=true");
        return;
      }
      ctx.redirect("/");
    } catch (Exception e) {
      System.err.println("--- ERROR EN LOGIN --- : ");
      e.printStackTrace();
      ctx.redirect("/login?error=true");
    }
  }

  public void mostrarRegistro(Context ctx) {
    ctx.render("/public/registro-usuario.hbs");
  }

  public void mostrarRegistroAdmin(Context ctx) {
    Map<String, Object> modelo = new HashMap<>();

    modelo.put("esAdmin", true);

    ctx.render("public/registro-donacion-persona.hbs", modelo);
  }

  public void registrarUsuario(Context ctx) {
    String mail = ctx.formParam("email");
    String password = ctx.formParam("password");

    Map<String, Object> modelo = new HashMap<>();
    String token = ctx.cookie("session");
    if (token != null && !token.isBlank()) {
      UsuarioLogueado usuario = new JwtRepositorio().obtenerUsuario(token);
      if (usuario.getRol().equals(Rol.ADMIN)) {
        modelo.put("esAdmin", true);
      }
    }

    try {
      //HttpResponse<String> response = new DonacionesHttpClient()
      //    .registrarUsuario(request);

      RegistroResponse response = new GrpcClientRegistroImplementation().registrarUsuario(
          mail, password, "DONANTE"
      );

      if (response.getExito()) {
        ctx.redirect("/login?registro=exitoso");
        return;
      } else {
        modelo.put("error", "No se pudo completar el registro.");
        System.err.println("Error de registro: " + response.getMensaje());
      }

    } catch (Exception e) {
      e.printStackTrace();
      modelo.put("error", "No fue posible comunicarse con el servidor.");
    }
    ctx.redirect("/login?registro=exitoso");
  }

  public void validarAutenticacion(@NotNull Context ctx) {
    String token = ctx.cookie("session");
    if (token == null || token.isBlank()) {
      ctx.redirect("/login");
      return;
    }

    try {
      UsuarioLogueado usuario = JwtRepositorio.Instance.obtenerUsuario(token);
      ctx.attribute("usuarioLogueado", usuario);
    } catch (Exception e) { // si es invalido o expiro, elimina la cookie y redirige al login
      ctx.header(
          "Set-Cookie",
          "session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
      );

      ctx.redirect("/login");
    }
  }

  public void mostrarUsuarios(@NotNull Context ctx) {
  }
  public void mostrarRegistroPersona(Context ctx) {
    ctx.render("public/registro-persona.hbs");
  }

  public void mostrarRegistroEntidad(Context ctx) {
    ctx.render("public/registro-entidad.hbs");
  }

  public void registrarPersona(Context ctx) {

    String password = ctx.formParam("password");
    if (password == null || !password.equals(ctx.formParam("confirmarPassword"))) {
      ctx.render("public/registro-persona.hbs", Map.of("error", "Las contraseñas no coinciden."));
      return;
    }

    String personeria = ctx.formParam("personeria");
    boolean esJuridica = "juridica".equalsIgnoreCase(personeria);

    String tipoPersona = esJuridica ? "JURIDICA" : "FISICA";

    //Uso para que si no tenga, no deje null, proto no acepta null
    String genero = Objects.requireNonNullElse(ctx.formParam("genero"), "");
    String razonSocial = Objects.requireNonNullElse(ctx.formParam("razonSocial"), "");
    String nombre = Objects.requireNonNullElse(ctx.formParam("nombre"), "");
    String apellido = Objects.requireNonNullElse(ctx.formParam("apellido"), "");
    String email = Objects.requireNonNullElse(ctx.formParam("email"), "");
    String telefono = Objects.requireNonNullElse(ctx.formParam("telefono"), "");
    String medioPreferido = Objects.requireNonNullElse(ctx.formParam("medioPreferido"), "EMAIL");
    String fechaNacimiento = "";
    String direccion = Objects.requireNonNullElse(ctx.formParam("direccion"), "");
    String dni = Objects.requireNonNullElse(ctx.formParam("dni"), "");

    if (!esJuridica) {
      String fechaNacStr = ctx.formParam("fechaNacimiento");
      try {
        LocalDate fecha = LocalDate.parse(fechaNacStr); // Verifica que exista en el calendario
        if (fecha.isAfter(LocalDate.now())) {
          ctx.render("public/registro-persona.hbs", Map.of("error", "La fecha de nacimiento no puede ser futura."));
          return;
        }
        fechaNacimiento = fecha.toString(); // Queda como "2000-05-14"
      } catch (Exception e) {
        ctx.render("public/registro-persona.hbs", Map.of("error", "Fecha de nacimiento inválida."));
        return;
      }
    }
    if (faltaAlguno(email, password, medioPreferido, dni, direccion, telefono)
            || (esJuridica && razonSocial.isBlank())
            || (!esJuridica && faltaAlguno(nombre, apellido, fechaNacimiento))) {
      ctx.render("public/registro-persona.hbs", Map.of("error", "Completá todos los campos obligatorios."));
      return;
    }
    try {
      RegistroResponse response = new GrpcClientRegistroImplementation().registrarPersona(
              tipoPersona,
              razonSocial,
              dni,
              email,
              telefono,
              medioPreferido,
              password,
              fechaNacimiento,
              nombre,
              apellido,
              genero,
              direccion
      );

      if (response.getExito()) {

        ctx.redirect("/login?registro=exitoso");
        return;
      }
      ctx.render("public/registro-persona.hbs", Map.of("error", response.getMensaje()));
    } catch (Exception e) {
      e.printStackTrace();
      ctx.render("public/registro-persona.hbs",
              Map.of("error", "No fue posible comunicarse con el servidor."));
    }
  }

  public void registrarEntidad(Context ctx) {
    String password = ctx.formParam("password");
    if (password == null || !password.equals(ctx.formParam("confirmarPassword"))) {
      ctx.render("public/registro-persona.hbs", Map.of("error", "Las contraseñas no coinciden."));
      return;
    }
    try {
      RegistroResponse response = new GrpcClientRegistroImplementation().registrarEntidad(
              ctx.formParam("razonSocial"),
              ctx.formParam("direccion"),
              ctx.formParam("email"),
              ctx.formParam("telefono"),
              ctx.formParam("tipo"),
              password);

      if (response.getExito()) {
        ctx.redirect("/login?registro=exitoso");
        return;
      }
      ctx.render("public/registro-entidad.hbs", Map.of("error", response.getMensaje()));
    } catch (Exception e) {
      e.printStackTrace();
      ctx.render("public/registro-entidad.hbs",
              Map.of("error", "No fue posible comunicarse con el servidor."));
    }
  }

  private boolean faltaAlguno(String... campos) {
    for (String c : campos) {
      if (c == null || c.isBlank()) return true;
    }
    return false;
  }

  public void verPerfil(@NotNull Context ctx) {
    String token = ctx.cookie("session");

    if (token == null || token.isBlank()) {
      ctx.redirect("/login");
      return;
    }

    try {
      UsuarioLogueado usuario =
          JwtRepositorio.Instance.obtenerUsuario(token);

      if (usuario == null) {
        ctx.redirect("/login");
        return;
      }

      Map<String, Object> model = new HashMap<>();
      model.put("rol", usuario.getRol().name());

      ctx.render("perfil.hbs", model);

    } catch (Exception e) {
      System.err.println("Error al mostrar perfil: " + e.getMessage());
      ctx.status(500).result("No se pudo cargar el perfil");
    }
  }

  public void obtenerDatosUsuario(@NotNull Context ctx) {
    String token = ctx.cookie("session");

    if (token == null || token.isBlank()) {
      ctx.status(401).json(Map.of("error", "No autenticado"));
      return;
    }

    try {
      UsuarioLogueado usuario =
          JwtRepositorio.Instance.obtenerUsuario(token);

      if (usuario == null) {
        ctx.status(401).json(Map.of("error", "No autenticado"));
        return;
      }

      DatosUsuarioResponse datos = clientUsuario
          .mostrarDatosUsuario(usuario.getId(), usuario.getRol());
      Map<String, Object> respuesta = new HashMap<>();

      respuesta.put("rol", usuario.getRol().name());
      respuesta.put("nombre", datos.getNombre());
      respuesta.put("apellido", datos.getApellido());
      respuesta.put("edad", datos.getEdad());
      respuesta.put("genero", datos.getGenero());
      respuesta.put("direccion", datos.getDireccion());
      respuesta.put("rubro", datos.getRubro());
      respuesta.put("tipoJuridica", datos.getTipoJuridica());
      respuesta.put("tipoEntidad", datos.getTipoEntidad());
      respuesta.put("telefono", datos.getTelefono());
      respuesta.put("mail", datos.getMailList());
      respuesta.put("tipoPersona", datos.getTipoPersona());

      ctx.json(respuesta);
    } catch (Exception e) {
      System.err.println("Error al obtener datos del usuario: " + e.getMessage());

      ctx.status(500).json(
          Map.of("error", "No se pudieron obtener los datos del usuario")
      );
    }
  }

  public void modificarDatosUsuario(@NotNull Context ctx) {
    String token = ctx.cookie("session");

    if (token == null || token.isBlank()) {
      ctx.status(401).json(Map.of("error", "No autenticado"));
      return;
    }
    try {
      UsuarioLogueado usuario = JwtRepositorio.Instance.obtenerUsuario(token);
      Long id = usuario.getId();
      Rol rol = usuario.getRol();
      if (id == null || rol == null) {
        ctx.status(401).json(Map.of("exito", false, "mensaje", "Sesión no válida."));
        return;
      }
      if (rol == Rol.ADMIN) {
        ctx.status(403).json(Map.of("exito", false, "mensaje", "El perfil de administrador es solo de consulta."));
        return;
      }

      ModificarDatosDto dto = ctx.bodyAsClass(ModificarDatosDto.class);

      ModificarDatosUsuarioResponse r = clientUsuario.modificarDatosUsuario(id, rol, dto);

      ctx.status(r.getExito() ? 200 : 400)
          .json(Map.of("exito", r.getExito(), "mensaje", r.getMensaje()));

    } catch (StatusRuntimeException e) {
      ctx.status(500).json(Map.of("exito", false,
          "mensaje", e.getStatus().getDescription() != null
              ? e.getStatus().getDescription() : "Error al actualizar el perfil."));
    }
  }

  public void cambiarContrasenia(@NotNull Context ctx) {
    String token = ctx.cookie("session");
    if (token == null || token.isBlank()) {
      ctx.status(401).json(Map.of("error", "No autenticado"));
      return;
    }
    try {
      UsuarioLogueado usuario = JwtRepositorio.Instance.obtenerUsuario(token);
      Long id = usuario.getId();
      Rol rol = usuario.getRol();
      if (id == null || rol == null) {
        ctx.status(401).json(Map.of("exito", false, "mensaje", "Sesión no válida."));
        return;
      }

      CambioContraseniaDto dto = ctx.bodyAsClass(CambioContraseniaDto.class);

      if (dto.viejaContrasenia == null || dto.nuevaContrasenia == null
          || dto.nuevaContrasenia.length() < 8) {
        ctx.status(400).json(Map.of("exito", false,
            "mensaje", "La nueva contraseña debe tener al menos 8 caracteres."));
        return;
      }
      if (dto.viejaContrasenia.equals(dto.nuevaContrasenia)) {
        ctx.status(400).json(Map.of("exito", false,
            "mensaje", "La nueva contraseña debe ser diferente de la actual."));
        return;
      }

      CambioContraseniaResponse r =
          clientUsuario.cambiarContrasenia(id, rol, dto.viejaContrasenia, dto.nuevaContrasenia);

      ctx.status(r.getExito() ? 200 : 400)
          .json(Map.of("exito", r.getExito(), "mensaje", r.getMensaje()));

    } catch (StatusRuntimeException e) {
      ctx.status(500).json(Map.of("exito", false,
          "mensaje", e.getStatus().getDescription() != null
              ? e.getStatus().getDescription() : "Error al cambiar la contraseña."));
    }
  }
}

// JSESSIONID=node01rra7at67x33zkdgq3rqze4ck0.node0
// JSESSIONID=node01rra7at67x33zkdgq3rqze4ck0.node0
// JSESSIONID=node01xqpogtx1ksio68qwagj8tpx0.node0
// JSESSIONID=node01xqpogtx1ksio68qwagj8tpx0.node0
// JSESSIONID=node01xqpogtx1ksio68qwagj8tpx0.node0

// client => COOKIE (puede mandar una cookie)
//
// <=  server (mantener la cookie como está)
// <=  server SET-COOKIE (cambia la cookie por otra)

// pero qué es la cookie?
// - podría ser un identificar de esa información de sesión (java)

// mecansimos para gestión de sesión
// - cookies
// - tokens al portador (bearer) (como una cabecera, tipicamente Authorization, como un query
// param, o como quieras)
//      - JWT => tipo de dato
