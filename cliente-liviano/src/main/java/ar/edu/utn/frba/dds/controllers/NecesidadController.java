package ar.edu.utn.frba.dds.controllers;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientNecesidadImplementation;
import ar.edu.utn.frba.dds.dto.NecesidadDto;
import ar.edu.utn.frba.dds.dto.UsuarioLogueado;
import ar.edu.utn.frba.dds.server.Server;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientRegistroImplementation;
import ar.edu.utn.frba.dds.dto.*;
import ar.edu.utn.frba.dds.grpc.AgregarMailResponse;
import com.registroServicegrpc.grpc.RegistroResponse;
import io.grpc.StatusRuntimeException;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import io.javalin.http.NotFoundResponse;

import java.util.*;

public class NecesidadController {

  private final GrpcClientNecesidadImplementation grpcNecesidadClient =
      Server.getClientNecesidad();

  private Map<String, Object> crearModeloBase(UsuarioLogueado usuarioLogueado) {
    Map<String, Object> model = new HashMap<>();
    model.put("logueado", usuarioLogueado != null);
    model.put("esBeneficiario", usuarioLogueado != null && "BENEFICIARIO".equalsIgnoreCase(String.valueOf(usuarioLogueado.getRol())));
    return model;
  }

  public void showNecesidades(Context ctx) {
    UsuarioLogueado usuarioLogueado = ctx.attribute("usuarioLogueado");
    if (usuarioLogueado == null) {
      ctx.redirect("/login");
      return;
    }
    Long idUsuario = null;
    if (usuarioLogueado != null) {
      idUsuario = usuarioLogueado.getId();
    } else {
      String rawEntidad = ctx.queryParam("entidadId");
      if (rawEntidad != null && !rawEntidad.isBlank()) {
        idUsuario = Long.parseLong(rawEntidad);
      }
    }

    List<NecesidadDto> necesidades = (idUsuario != null)
            ? grpcNecesidadClient.listarPorEntidad(idUsuario)
            : Collections.emptyList();

    Map<String, Object> model = crearModeloBase(usuarioLogueado);
    model.put("idUsuario", idUsuario);
    model.put("entidadId", idUsuario);
    model.put("titulo", "Mis Necesidades");
    model.put("necesidades", necesidades);

    ctx.render("beneficiarios/necesidades/necesidades.hbs", model);
  }

  public void showNecesidad(Context ctx) {
    UsuarioLogueado usuarioLogueado = ctx.attribute("usuarioLogueado");
    if (usuarioLogueado == null) {
      ctx.redirect("/login");
      return;
    }
    Long id = Long.parseLong(ctx.pathParam("id"));
    NecesidadDto necesidad;
    try {
      necesidad = grpcNecesidadClient.obtenerDetalle(id);
    } catch (StatusRuntimeException e) {
    if (e.getStatus().getCode() == io.grpc.Status.Code.NOT_FOUND) {
      throw new NotFoundResponse("La necesidad solicitada no existe."); // 404
    }
    throw e;
  }

    if (necesidad == null) {
    throw new io.javalin.http.NotFoundResponse("La necesidad solicitada no existe.");
  }

    if (!usuarioLogueado.getId().equals(necesidad.getEntidadId())) {
    throw new io.javalin.http.ForbiddenResponse("No tenés permiso para ver esta necesidad."); // 403
  }
    Map<String, Object> model = crearModeloBase(usuarioLogueado);
    model.put("id", id);
    model.put("necesidad", necesidad);

    ctx.render("beneficiarios/necesidades/necesidadDetalle.hbs", model);
  }

  //Crear la necesidadd
  public void mostrarFormularioCrear(Context ctx) {
    ctx.sessionAttribute("borrador_peticiones", new ArrayList<PeticionBorradorDTO>());
    ctx.sessionAttribute("borrador_desc", "");
    ctx.sessionAttribute("borrador_dias", "");
    renderizarFormulario(ctx, null);
  }

  public void filtrarCategoria(Context ctx) {
    guardarCamposGeneralesEnSesion(ctx);
    String categoria = ctx.formParam("categoriaSeleccionada");
    renderizarFormulario(ctx, categoria);
  }

  public void agregarItemBorrador(Context ctx){
    guardarCamposGeneralesEnSesion(ctx);
    String subclase =  ctx.formParam("subclase");
    String cantStr = ctx.formParam("cantidadRequerida");
    if (subclase != null && cantStr != null && !cantStr.isBlank()){
      List <PeticionBorradorDTO> lista = ctx.sessionAttribute("borrador_peticiones");
      if (lista == null) lista = new ArrayList<>();
      lista.add(new PeticionBorradorDTO(subclase, Double.parseDouble(cantStr)));
      ctx.sessionAttribute("borrador_peticiones",lista);
    }
    renderizarFormulario(ctx,null);
  }

  public void quitarItemBorrador(Context ctx){
    guardarCamposGeneralesEnSesion(ctx);
    int index = Integer.parseInt(ctx.pathParam("index"));
    List <PeticionBorradorDTO> lista = ctx.sessionAttribute("borrador_peticiones");
    if (lista != null && index >=0 &&index <lista.size()){
      lista.remove(index);
    }
    renderizarFormulario(ctx,null);
  }

  public void crearNecesidadConPeticiones(Context ctx) {
    UsuarioLogueado usuarioLogueado = ctx.attribute("usuarioLogueado");

    if (usuarioLogueado == null) {
      ctx.redirect("/login");
      return;
    }

    Long entidadId = usuarioLogueado.getId();
    String descripcion = ctx.formParam("descripcion");
    String diasStr = ctx.formParam("diasRecurrencia");
    Integer diasRecurrencia = (diasStr != null && !diasStr.isBlank()) ? Integer.parseInt(diasStr) : null;
    String tipo = (diasRecurrencia != null && diasRecurrencia > 0) ? "RECURRENTE" : "NORMAL";
    List<PeticionBorradorDTO> peticiones = ctx.sessionAttribute("borrador_peticiones");
    if (peticiones == null || peticiones.isEmpty()){
      guardarCamposGeneralesEnSesion(ctx);
      renderizarFormulario(ctx,null);
      return;
    }

    Long necesidadId = grpcNecesidadClient.crearNecesidad(entidadId,descripcion,tipo,diasRecurrencia);
    if (necesidadId != null){
      for (PeticionBorradorDTO p:peticiones){
        grpcNecesidadClient.agregarPeticion(necesidadId,p.getSubclase(),p.getCantidad());
      }
      ctx.consumeSessionAttribute("borrador_peticiones");
      ctx.consumeSessionAttribute("borrador_desc");
      ctx.consumeSessionAttribute("borrador_dias");
      ctx.redirect("/necesidades/" + necesidadId);
    }
  }

  public void guardarCamposGeneralesEnSesion(Context ctx) {
    String desc = ctx.formParam("descripcion");
    if (desc != null) {
      ctx.sessionAttribute("borrador_desc", desc);
    }
    String dias = ctx.formParam("diasRecurrencia");
    if (dias != null) {
      ctx.sessionAttribute("borrador_dias", dias);
    }
  }

  public void renderizarFormulario(Context ctx, String categoriaElegida){
    Map <String,Object> model = new HashMap<>();
    model.put("categorias",grpcNecesidadClient.obtenerCategorias());
    model.put("borradorDescripcion",ctx.sessionAttribute("borrador_desc"));
    String diasGuardados = ctx.sessionAttribute("borrador_dias");
    model.put("es7", "7".equals(diasGuardados));
    model.put("es15", "15".equals(diasGuardados));
    model.put("es30", "30".equals(diasGuardados));
    model.put("es60", "60".equals(diasGuardados));
    model.put("peticionesBorrador",ctx.sessionAttribute("borrador_peticiones"));
    if (categoriaElegida != null && !categoriaElegida.isBlank()){
      model.put("categoriaActual", categoriaElegida);
      model.put("subcategorias", grpcNecesidadClient.obtenerSubcategorias(categoriaElegida));
    }
    ctx.render("beneficiarios/necesidades/creacion-necesidades.hbs", model);
  }

  public void subirAdjunto(Context ctx) {
    UsuarioLogueado usuarioLogueado = ctx.attribute("usuarioLogueado");
    if (usuarioLogueado == null) {
      ctx.redirect("/login");
      return;
    }

    Long id = Long.parseLong(ctx.pathParam("id"));
    NecesidadDto necesidad = grpcNecesidadClient.obtenerDetalle(id);
    if (necesidad == null) {
      throw new NotFoundResponse("La necesidad solicitada no existe.");
    }
    if (!usuarioLogueado.getId().equals(necesidad.getEntidadId())) {
      ctx.redirect("/necesidades");
      return;
    }

    String url = ctx.formParam("url");
    if (url != null && !url.isBlank()) {
      System.out.println("URL recibida: " + url);
      grpcNecesidadClient.agregarAdjunto(id, url.trim());
    }

    ctx.redirect("/necesidades/" + id);
  }

  public void mostrarFormularioAgregarMail(Context ctx){
    Map<String, Object> modelo = new HashMap<>();
    if ("exitoso".equals(ctx.queryParam("registro"))) {
      modelo.put("exito", "Mail de contacto agregado correctamente.");
    }

    ctx.render("beneficiarios/necesidades/agregar-mail-contacto.hbs", modelo);
  }

  public void agregarMail(Context ctx) {
    UsuarioLogueado usuarioLogueado = ctx.attribute("usuarioLogueado");
    if (usuarioLogueado == null) {
      ctx.redirect("/login");
      return;
    }
    String mail = ctx.formParam("email");
    if (mail == null || mail.isBlank()) {
      ctx.render("beneficiarios/necesidades/agregar-mail-contacto.hbs",
              Map.of("error", "Ingresá un email válido."));
      return;
    }
    Long entidadId = usuarioLogueado.getId();
    try {
      AgregarMailResponse response = new GrpcClientNecesidadImplementation().agregarMail(
              entidadId,
              mail.trim()
      );
      if (response.getExito()) {
        ctx.redirect("/necesidades/agregar-mail?registro=exitoso");
        return;
      }
      ctx.render("beneficiarios/necesidades/agregar-mail-contacto.hbs",
              Map.of("error", response.getMensaje()));
    } catch (Exception e) {
      e.printStackTrace();
      ctx.render("beneficiarios/necesidades/agregar-mail-contacto.hbs",
              Map.of("error", "No fue posible comunicarse con el servidor."));
    }
  }
}