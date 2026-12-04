package ar.edu.utn.frba.dds.main;

import ar.edu.utn.frba.dds.repositories.autenticacion.JwtRepositorio;
import io.javalin.http.Context;
import io.javalin.http.UnauthorizedResponse;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

import java.util.List;

public class FiltroAutenticacion {

  private static final String CLAVE_SERVICIO = System.getenv("SERVICE_API_KEY");

  private static final List<String> PUBLICAS= List.of("/auth/login","/auth/registro");

  private static final List<String> PREFIJOS_LIBRES = List.of("/matchmaking/ejecuciones","/uploads/","/public/");


  public static void exigir(Context ctx){
    String ruta = ctx.path();

    if(PUBLICAS.contains(ruta) || PREFIJOS_LIBRES.stream().anyMatch(ruta::startsWith)){
      return;
    }

    // otro servicio (logística) con la clave compartida
    String claveRecibida = ctx.header("X-Service-Token");
    if(CLAVE_SERVICIO != null && !CLAVE_SERVICIO.isBlank() && CLAVE_SERVICIO.equals(claveRecibida)){
      return;
    }

    // una persona con sesión iniciada
    String encabezado = ctx.header("Authorization");
    if (encabezado == null || !encabezado.startsWith("Bearer ")) {
      throw new UnauthorizedResponse("Falta el token");
    }

    try {
      Claims datos = JwtRepositorio.Instance.validar(encabezado.substring(7));
      ctx.attribute("rol", datos.get("rol", String.class));
    } catch (JwtException | IllegalArgumentException e) {
      throw new UnauthorizedResponse("Token inválido o vencido");
    }
  }



}
