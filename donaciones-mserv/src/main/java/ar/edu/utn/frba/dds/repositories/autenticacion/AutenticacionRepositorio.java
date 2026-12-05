package ar.edu.utn.frba.dds.repositories.autenticacion;

import ar.edu.utn.frba.dds.exceptions.CredencialesInvalidasException;
import ar.edu.utn.frba.dds.exceptions.MailAlreadyRegisteredException;
import ar.edu.utn.frba.dds.exceptions.UsuarioNotFoundException;
import ar.edu.utn.frba.dds.model.donantes.Persona;
import ar.edu.utn.frba.dds.model.usuarios.Rol;
import ar.edu.utn.frba.dds.model.usuarios.Usuario;
import ar.edu.utn.frba.dds.repositories.DonanteRepository;
import ar.edu.utn.frba.dds.repositories.usuarios.UsuariosRepositorio;
import org.mindrot.jbcrypt.BCrypt;

public class AutenticacionRepositorio {
  public static final AutenticacionRepositorio Instance = new AutenticacionRepositorio();

  public String autenticarUsuario(String email, String password) {
    Usuario usuario = UsuariosRepositorio.Instance.buscarXmail(email);

    if (usuario == null) {
      throw new UsuarioNotFoundException(email);
    } else if (!BCrypt.checkpw(password, usuario.getHashPassword())) {
      throw new CredencialesInvalidasException(email);
    }

    return JwtRepositorio.Instance.generarToken(usuario);
  }

  public Usuario validarDatosRegistro(String mail, String password, String rol) {
    try {
      UsuariosRepositorio.Instance.buscarXmail(mail);
      throw new MailAlreadyRegisteredException(mail);
    } catch (UsuarioNotFoundException e) {
    }
    Persona personaExistente = DonanteRepository.Instance.buscarXmail(mail);
    if (personaExistente != null) {
      throw new MailAlreadyRegisteredException(mail);
    }
<<<<<<< Updated upstream
    String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());
    return new Usuario(Rol.strTo(rol), mail, hashedPassword);
  }
=======

    return new Usuario(Rol.strTo(rol), mail, BCrypt.hashpw(password, BCrypt.gensalt()));}

>>>>>>> Stashed changes
}
