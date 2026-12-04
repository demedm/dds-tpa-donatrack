package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.dto.UsuarioLogueado;
import ar.edu.utn.frba.dds.session.Rol;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;

import java.util.ArrayList;
import java.util.List;

public class RolMiddleware {
  public Rol rolPermitido;
  public List<Rol> rolesPermitidos = new ArrayList<>();

  public RolMiddleware(Rol rolPermitido) {
    this.rolPermitido = rolPermitido;
    rolesPermitidos.add(rolPermitido);
  }

  public void validarPermisos(Context ctx) {
    UsuarioLogueado usuario = ctx.attribute("usuarioLogueado");

    if (usuario == null) {
      ctx.status(403);
      ctx.redirect("/login");
      return;
    }

    else if (!rolesPermitidos.contains(usuario.getRol())) {
      throw new ForbiddenResponse("No tenés permisos para acceder a esta página.");
    }

  }

  public void agregarRol(Rol rolPermitido) {
    if (rolesPermitidos.contains(rolPermitido)) {
      System.out.println("Rol ya permitido.");
      return;
    }
    rolesPermitidos.add(rolPermitido);
  }

}
