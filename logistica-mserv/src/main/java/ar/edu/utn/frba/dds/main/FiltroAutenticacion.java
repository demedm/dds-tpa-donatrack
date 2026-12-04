package ar.edu.utn.frba.dds.main;

import ar.edu.utn.frba.dds.repositories.autenticacion.JwtRepositorio;
import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;

import java.util.List;

// Rechaza con 401 las peticiones HTTP que no traen un token de usuario válido
// ni la clave de servicio.
public class FiltroAutenticacion {

  private static final String CLAVE_SERVICIO = System.getenv("SERVICE_API_KEY");

  // el planificador (otro proceso) llama a esta ruta sin token de usuario
  private static final List<String> PREFIJOS_LIBRES = List.of("/callback/planificaciones", "/assets/");

  public static void exigir(Context ctx) {
    String ruta = ctx.path();

    if (PREFIJOS_LIBRES.stream().anyMatch(ruta::startsWith)) {
      return;
    }

    // otro servicio con la clave compartida
    String claveRecibida = ctx.header("X-Service-Token");
    if (CLAVE_SERVICIO != null && !CLAVE_SERVICIO.isBlank() && CLAVE_SERVICIO.equals(claveRecibida)) {
      return;
    }

    // una persona con sesión iniciada
    String encabezado = ctx.header("Authorization");
    if (encabezado == null || !encabezado.startsWith("Bearer ")) {
      throw new UnauthorizedResponse("Falta el token");
    }

    try {
      var usuario = JwtRepositorio.Instance.obtenerUsuario(encabezado.substring(7));
      ctx.attribute("rol", usuario.getRol());
    } catch (Exception e) {
      throw new UnauthorizedResponse("Token inválido o vencido");
    }
  }
}
