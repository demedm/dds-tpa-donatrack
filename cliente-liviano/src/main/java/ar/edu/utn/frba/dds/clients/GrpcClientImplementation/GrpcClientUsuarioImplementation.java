package ar.edu.utn.frba.dds.clients.GrpcClientImplementation;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClient.DonacionClient;
import ar.edu.utn.frba.dds.dto.ModificarDatosDto;
import ar.edu.utn.frba.dds.grpc.CambioContraseniaRequest;
import ar.edu.utn.frba.dds.grpc.CambioContraseniaResponse;
import ar.edu.utn.frba.dds.grpc.DatosUsuarioRequest;
import ar.edu.utn.frba.dds.grpc.DatosUsuarioResponse;
import ar.edu.utn.frba.dds.grpc.ModificarDatosUsuarioRequest;
import ar.edu.utn.frba.dds.grpc.ModificarDatosUsuarioResponse;
import ar.edu.utn.frba.dds.grpc.UsuarioServiceGrpc;
import ar.edu.utn.frba.dds.session.Rol;
import com.rutasServiceGrpc.grpc.RutaServiceGrpc;
import com.rutasServiceGrpc.grpc.RutasRequest;

public class GrpcClientUsuarioImplementation extends DonacionClient {
  private final UsuarioServiceGrpc.UsuarioServiceBlockingStub stub;

  public GrpcClientUsuarioImplementation() {
    this.stub = UsuarioServiceGrpc.newBlockingStub(channel);
  }

  public DatosUsuarioResponse mostrarDatosUsuario(Long id, Rol rol) {
    DatosUsuarioRequest request = DatosUsuarioRequest.newBuilder()
        .setId(id)
        .setRol(rol.name())
        .build();
    return stub.mostrarDatosUsuario(request);
  }

  public ModificarDatosUsuarioResponse modificarDatosUsuario(Long id, Rol rol, ModificarDatosDto dto) {
    ModificarDatosUsuarioRequest.Builder b = ModificarDatosUsuarioRequest.newBuilder()
        .setId(id)
        .setRol(rol.name())
        .setNombre(nz(dto.nombre))
        .setApellido(nz(dto.apellido))
        .setGenero(nz(dto.genero))
        .setDireccion(nz(dto.direccion))
        .setRubro(nz(dto.rubro))
        .setTipoEntidad(nz(dto.tipoEntidad))
        .setTipoJuridica(nz(dto.tipoJuridica))
        .setTelefono(nz(dto.telefono))
        .setEdad(dto.edad != null ? dto.edad : 0);
    if (dto.mail != null) b.addAllMail(dto.mail);
    return stub.modificarDatosUsuario(b.build());
  }

  private static String nz(String s) { return s != null ? s : ""; }

  public CambioContraseniaResponse cambiarContrasenia(Long id, Rol rol, String vieja, String nueva) {
    CambioContraseniaRequest request = CambioContraseniaRequest.newBuilder()
        .setId(id)
        .setRol(rol.name())
        .setViejaContrasenia(vieja)
        .setNuevaContrasenia(nueva)
        .build();
    return stub.cambiarContrasenia(request);
  }
}
