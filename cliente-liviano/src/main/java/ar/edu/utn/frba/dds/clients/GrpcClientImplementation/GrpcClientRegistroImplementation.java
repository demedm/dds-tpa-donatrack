package ar.edu.utn.frba.dds.clients.GrpcClientImplementation;

import com.authServicegrpc.grpc.AuthServiceGrpc;
import com.authServicegrpc.grpc.LoginResponse;
import com.registroServicegrpc.grpc.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.mindrot.jbcrypt.BCrypt;

public class GrpcClientRegistroImplementation {
  private final RegistroServiceGrpc.RegistroServiceBlockingStub stub;

  public GrpcClientRegistroImplementation() {
    String host = System.getenv().getOrDefault("DONACIONES_GRPC_HOST", "localhost");
    int port = Integer.parseInt(System.getenv().getOrDefault("DONACIONES_GRPC_PORT", "9090"));

    ManagedChannel channel = ManagedChannelBuilder
            .forAddress(host, port)
            .usePlaintext()
            .build();

    this.stub = RegistroServiceGrpc.newBlockingStub(channel);
  }

  public RegistroResponse registrarPersona(
          String tipoPersona,
          String razonSocial,
          String dni,
          String mail,
          String telefono,
          String medioPreferido,
          String password,
          String fechaNacimiento,
          String nombre,
          String apellido,
          String genero,
          String direccion) {

    String identificador = "JURIDICA".equalsIgnoreCase(tipoPersona) ? razonSocial : nombre;

    return stub.registrarPersona(
            RegistroPersonaRequest.newBuilder()
                    .setTipoPersona(tipoPersona)
                    .setNombreIdentificador(identificador)
                    .setMailDonante(mail)
                    .setTelefonoDonante(telefono)
                    .setMedioPreferido(medioPreferido)
                    .setPassword(BCrypt.hashpw(password, BCrypt.gensalt()))
                    .setNombre(nombre)
                    .setApellido(apellido)
                    .setEdad(fechaNacimiento)
                    .setGenero(genero)
                    .setDireccion(direccion)
                    .setDni(dni)
                    .build());
  }
  public RegistroResponse registrarEntidad(String razonSocial, String direccion, String mail,
                                           String telefono, String tipo,String password) {
    return stub.registrarEntidad(
            RegistroBeneficiariaRequest.newBuilder()
                    .setRazonSocial(razonSocial)
                    .setDireccion(direccion)
                    .setMailContacto(mail)
                    .setTelefonoBeneficiario(telefono)
                    .setTipo(tipo)
                    .setPassword(BCrypt.hashpw(password, BCrypt.gensalt()))
                    .build());
  }

  public RegistroResponse registrarUsuario(String email, String password, String rol) {
    String hashpass = BCrypt.hashpw(password, BCrypt.gensalt());
    return stub.registrarUsuario(
        RegistroUsuarioRequest.newBuilder()
            .setMail(email)
            .setPassword(hashpass)
            .setRol(rol)
            .build()
    );
  }
}
