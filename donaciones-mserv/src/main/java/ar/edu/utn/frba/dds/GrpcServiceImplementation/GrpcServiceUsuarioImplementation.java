package ar.edu.utn.frba.dds.GrpcServiceImplementation;

import ar.edu.utn.frba.dds.grpc.CambioContraseniaRequest;
import ar.edu.utn.frba.dds.grpc.CambioContraseniaResponse;
import ar.edu.utn.frba.dds.grpc.DatosUsuarioRequest;
import ar.edu.utn.frba.dds.grpc.DatosUsuarioResponse;
import ar.edu.utn.frba.dds.grpc.ModificarDatosUsuarioRequest;
import ar.edu.utn.frba.dds.grpc.ModificarDatosUsuarioResponse;
import ar.edu.utn.frba.dds.grpc.RegistroUsuarioResponse;
import ar.edu.utn.frba.dds.grpc.UsuarioRequest;
import ar.edu.utn.frba.dds.grpc.UsuarioServiceGrpc;
import ar.edu.utn.frba.dds.model.donantes.Genero;
import ar.edu.utn.frba.dds.model.donantes.Persona;
import ar.edu.utn.frba.dds.model.donantes.PersonaFisica;
import ar.edu.utn.frba.dds.model.donantes.PersonaJuridica;
import ar.edu.utn.frba.dds.model.donantes.TipoEntidadJuridica;
import ar.edu.utn.frba.dds.model.entidad.EntidadBeneficiaria;
import ar.edu.utn.frba.dds.model.medioscontacto.Mail;
import ar.edu.utn.frba.dds.model.medioscontacto.Telefono;
import ar.edu.utn.frba.dds.model.usuarios.Rol;
import ar.edu.utn.frba.dds.model.usuarios.Usuario;
import ar.edu.utn.frba.dds.repositories.DonanteRepository;
import ar.edu.utn.frba.dds.repositories.EntidadRepository;
import ar.edu.utn.frba.dds.repositories.usuarios.UsuariosRepositorio;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.mindrot.jbcrypt.BCrypt;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class GrpcServiceUsuarioImplementation
    extends UsuarioServiceGrpc.UsuarioServiceImplBase {

  public void registrarUsuario(
      UsuarioRequest request,
      StreamObserver<RegistroUsuarioResponse> responseObserver) {

    try {
      // 1. Obtener los datos del usuario.
      Long id = request.getId();
      String email = request.getEmail();
      String rol = request.getRol();

      // 2. Registrar el usuario en Logística.
      RegistroUsuarioResponse response =
          RegistroUsuarioResponse.newBuilder()
              .setExito(true)
              .setMensaje("Usuario registrado correctamente en Logística")
              .build();

      responseObserver.onNext(response);
      responseObserver.onCompleted();

    } catch (Exception e) {
      RegistroUsuarioResponse response =
          RegistroUsuarioResponse.newBuilder()
              .setExito(false)
              .setMensaje(e.getMessage() != null
                  ? e.getMessage()
                  : "Error al registrar usuario")
              .build();

      responseObserver.onNext(response);
      responseObserver.onCompleted();
    }
  }

  @Override
  public void mostrarDatosUsuario(DatosUsuarioRequest request,
                                  StreamObserver<DatosUsuarioResponse> responseObserver) {

    try {
      Long id = request.getId();
      System.out.println("ID recibido: " + id);

      DatosUsuarioResponse.Builder response =
          DatosUsuarioResponse.newBuilder();
      var us = UsuariosRepositorio.Instance.buscarXdominioId(id);
      Usuario usuario = us.stream().filter(u ->
          Objects.equals(u.getRol().toString(), request.getRol())).toList().get(0);
      if (usuario == null) {
        responseObserver.onError(
            Status.NOT_FOUND
                .withDescription("No se encontró el usuario con dominioId: " + id)
                .asRuntimeException()
        );
        return;
      }

      if (usuario.getRol() == Rol.DONANTE) {
        Persona donante = DonanteRepository.Instance.buscarPorId(id);
        if (donante == null) {
          throw new IllegalStateException("No se encontró el donante con ID: " + id);
        }
        if (donante instanceof PersonaFisica personaFisica) {
          response
              .setNombre(personaFisica.getNombreIdentificador())
              .setApellido(personaFisica.getApellido() != null ?
                  personaFisica.getApellido() : "")
              .setEdad(personaFisica.getEdad())
              .setGenero(personaFisica.getGenero() != null
                  ? personaFisica.getGenero().name()
                  : "")
              .setDireccion(personaFisica.getDireccionActual() != null ?
                  personaFisica.getDireccionActual() : "")
              .setTipoPersona("FISICA");
          agregarMail(response, personaFisica.getMail());

        } else if (donante instanceof PersonaJuridica personaJuridica) {
          response
              .setNombre(personaJuridica.getNombreIdentificador())
              .setRubro(personaJuridica.getRubro())
              .setTipoJuridica(personaJuridica.getTipo().name())
              .setTipoPersona("JURIDICA");
          agregarMail(response, personaJuridica.getMail());
        }
      } else if (usuario.getRol() == Rol.BENEFICIARIO) {
        EntidadBeneficiaria beneficiaria = EntidadRepository.Instance.obtenerPorId(id);
        response.setDireccion(beneficiaria.getDireccion())
            .setNombre(beneficiaria.getRazonSocial())
            .setTipoEntidad(beneficiaria.getTipoEntidad());
        if (beneficiaria.getMailsContacto() != null) {
          response.addAllMail(
              beneficiaria.getMailsContacto().stream()
                  .filter(Objects::nonNull)
                  .map(Mail::getDireccionMail)
                  .filter(Objects::nonNull)
                  .toList()
          );
        }

        if (beneficiaria.getTelefono() != null) {
          response.setTelefono(
              strIsNotNull(beneficiaria.getTelefono().nroTelefono)
          );
        }

      } else if (usuario.getRol() == Rol.ADMIN) {
        response.addMail(strIsNotNull(usuario.getEmail()));
      } else {
        throw new IllegalArgumentException("Rol de usuario no soportado");
      }

      responseObserver.onNext(response.build());
      responseObserver.onCompleted();
    } catch (Exception e) {
      responseObserver.onError(Status.INTERNAL
          .withDescription("Ocurrió un error: " + e)
              .withCause(e)
          .asRuntimeException());
      throw e;
    }
  }

  private void agregarMail(DatosUsuarioResponse.Builder response, Mail mail) {
    if (mail != null && mail.getDireccionMail() != null
        && !mail.getDireccionMail().isBlank()) {
      response.addMail(mail.getDireccionMail());
    }
  }

  private String strIsNotNull(String str) {
    return str != null ? str : "";
  }

  @Override
  public void modificarDatosUsuario(ModificarDatosUsuarioRequest request,
                                    StreamObserver<ModificarDatosUsuarioResponse> responseObserver) {
    try {
      Long id = request.getId();
      Rol rol = Rol.valueOf(request.getRol());

      List<String> mails = request.getMailList().stream()
          .map(String::trim).filter(m -> !m.isBlank()).toList();
      for (String m : mails) {
        if (!m.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
          responder(responseObserver, false, "El correo \"" + m + "\" no es válido.");
          return;
        }
      }

      switch (rol) {
        case DONANTE -> {
          Persona donante = DonanteRepository.Instance.buscarPorId(id);
          if (donante == null) { responder(responseObserver, false, "Donante no encontrado."); return; }

          if (donante instanceof PersonaFisica pf) {
            if (request.getNombre().isBlank() || request.getApellido().isBlank()) {
              responder(responseObserver, false, "Nombre y apellido son obligatorios."); return;
            }
            pf.setNombreIdentificador(request.getNombre());
            pf.setApellido(request.getApellido());
            pf.setEdad(request.getEdad());
            pf.setGenero(request.getGenero().isBlank() ? null : Genero.valueOf(request.getGenero().toUpperCase()));
            pf.setDireccionActual(request.getDireccion());
            if (!mails.isEmpty()) pf.setMail(new Mail(mails.get(0)));
          } else if (donante instanceof PersonaJuridica pj) {
            pj.setNombreIdentificador(request.getNombre());
            pj.setRubro(request.getRubro());
            pj.setTipo(TipoEntidadJuridica.valueOf(request.getTipoJuridica()));
            if (!mails.isEmpty()) pj.setMail(new Mail(mails.get(0)));
          }
          DonanteRepository.Instance.actualizar(donante); // o actualizar/merge, según tu repo
        }
        case BENEFICIARIO -> {
          EntidadBeneficiaria e = EntidadRepository.Instance.obtenerPorId(id);
          if (e == null) { responder(responseObserver, false, "Entidad no encontrada."); return; }
          e.setRazonSocial(request.getNombre());
          e.setDireccion(request.getDireccion());
          e.setTipo(request.getTipoEntidad());
          e.setMailsContacto(mails.stream().map(Mail::new).collect(Collectors.toList()));
          e.setTelefono(new Telefono(request.getTelefono()));
          EntidadRepository.Instance.actualizar(e);
        }
        default -> {
          responder(responseObserver, false, "Rol no soportado para edición.");
          return;
        }
      }

      responder(responseObserver, true, "Datos actualizados correctamente.");

    } catch (IllegalArgumentException e) { // valueOf de enums inválidos
      responder(responseObserver, false, "Algún valor ingresado no es válido: " + e.getMessage());
    } catch (Exception e) {
      e.printStackTrace();
      responseObserver.onError(Status.INTERNAL
          .withDescription("Error al actualizar: " + e).asRuntimeException());
    }
  }

  private void responder(StreamObserver<ModificarDatosUsuarioResponse> obs, boolean exito, String msg) {
    obs.onNext(ModificarDatosUsuarioResponse.newBuilder().setExito(exito).setMensaje(msg).build());
    obs.onCompleted();
  }

  @Override
  public void cambiarContrasenia(CambioContraseniaRequest request,
                                 StreamObserver<CambioContraseniaResponse> obs) {
    try {
      Rol rol = Rol.valueOf(request.getRol());
      Usuario usuario = UsuariosRepositorio.Instance
          .buscarXdominioIdYRol(request.getId(), rol);

      if (usuario == null) {
        responderp(obs, false, "Usuario no encontrado.");
        return;
      }
      if (request.getNuevaContrasenia().length() < 8) {
        responderp(obs, false, "La nueva contraseña debe tener al menos 8 caracteres.");
        return;
      }
      if (!BCrypt.checkpw(request.getViejaContrasenia(), usuario.getHashPassword())) {
        responderp(obs, false, "La contraseña actual es incorrecta.");
        return;
      }

      usuario.setHashPassword(BCrypt.hashpw(request.getNuevaContrasenia(), BCrypt.gensalt()));
      UsuariosRepositorio.Instance.actualizar(usuario); // en transacción si usás Hibernate

      responderp(obs, true, "Tu contraseña fue actualizada correctamente.");

    } catch (Exception e) {
      e.printStackTrace();
      obs.onError(Status.INTERNAL
          .withDescription("Error al cambiar la contraseña: " + e)
          .asRuntimeException());
    }
  }

  private void responderp(StreamObserver<CambioContraseniaResponse> obs, boolean exito, String msg) {
    obs.onNext(CambioContraseniaResponse.newBuilder().setExito(exito).setMensaje(msg).build());
    obs.onCompleted();
  }

}
