package ar.edu.utn.frba.dds.model.donantes;
import ar.edu.utn.frba.dds.model.notificaciones.Notificador;
import ar.edu.utn.frba.dds.model.importerdonantes.ImporterDonantes;
import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import javax.persistence.EntityManager;
import ar.edu.utn.frba.dds.model.usuarios.Rol;
import ar.edu.utn.frba.dds.model.usuarios.Usuario;
import org.mindrot.jbcrypt.BCrypt;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class RegistroDonante implements WithSimplePersistenceUnit {
  public static final RegistroDonante Instance = new RegistroDonante();

  private final Notificador notificador = new Notificador();

  public RegistroDonante() {
  }

  public void registrarDonante(Persona nuevoDonante) {
    Optional<Persona> existente = buscarPorEmail(nuevoDonante.getMail().getMedioContacto());

    // withTransaction para manejar el begin/commit automáticamente
    withTransaction(() -> {
      if (existente.isPresent()) {
        Persona personaGuardada = existente.get();
        personaGuardada.actualizarInfo(nuevoDonante);
        entityManager().merge(personaGuardada); // Actualizamos en BD
        System.out.println("Donante actualizado");
      } else {
        entityManager().persist(nuevoDonante); // Insertamos en BD
        System.out.println("Nuevo donante registrado");
        // envia la notificación
        //notificador.enviarNotificacionA(nuevoDonante, "Bienvenido a DonaTrack!");
      }
    });
  }

  public void importarDonantesDesdeCSVFile(String filePath) {
    new ImporterDonantes().importarDonantes(filePath, this);
  }

  public Optional<Persona> buscarPorEmail(String direccionMail) {
    // Consulta HQL buscando por la columna embebida
    return entityManager()
        .createQuery("SELECT p FROM Persona p WHERE p.mail.direccionMail = :email", Persona.class)
        .setParameter("email", direccionMail)
        .getResultList()
        .stream()
        .findFirst();
  }

  public List<Persona> buscarInactivosDesde(LocalDate fecha) {
    // Ya te dejo armada la consulta de inactivos para cuando envíes las notificaciones por inactividad
    return entityManager()
        .createQuery("SELECT p FROM Persona p WHERE p.ultimaActividad <= :fecha", Persona.class)
        .setParameter("fecha", fecha)
        .getResultList();
  }

  public List<Persona> getRegistroDonantes() {
    // Devuelve todos los registros de la tabla persona
    return entityManager()
        .createQuery("SELECT p FROM Persona p", Persona.class)
        .getResultList();
  }

  // Agrego este método que es el que estabas usando en DonanteController.java
  public boolean eliminarPorEmail(String email) {
    Optional<Persona> existente = buscarPorEmail(email);
    if (existente.isPresent()) {
      withTransaction(() -> {
        entityManager().remove(existente.get()); // Borra de la BD
      });
      return true;
    }
    return false;
  }

  public void registrarDonantesEnLote(List<Persona> nuevosDonantes) {
    EntityManager em = entityManager();
    String hashTemporal = org.mindrot.jbcrypt.BCrypt.hashpw("DonaTrack2026!", org.mindrot.jbcrypt.BCrypt.gensalt());

    try {
      em.getTransaction().begin();

      // 1. Precargamos donantes existentes por email (evita 20.000 SELECTs)
      java.util.Map<String, Persona> existentesPorMail = new java.util.HashMap<>();
      em.createQuery("SELECT p FROM Persona p", Persona.class)
          .getResultList()
          .forEach(p -> {
            if (p.getMail() != null && p.getMail().getMedioContacto() != null) {
              existentesPorMail.put(p.getMail().getMedioContacto().toLowerCase(), p);
            }
          });

      // 2. Precargamos emails que ya tienen Usuario para no violar el unique constraint
      java.util.Set<String> usuariosExistentes = new java.util.HashSet<>(
          em.createQuery("SELECT lower(u.email) FROM Usuario u", String.class).getResultList()
      );

      int contador = 0;
      for (Persona nuevo : nuevosDonantes) {
        String email = nuevo.getMail().getMedioContacto().toLowerCase();
        Persona existente = existentesPorMail.get(email);

        if (existente != null) {
          // Actualizamos sin riesgo de NullPointerException en identificacion
          existente.setNombreIdentificador(nuevo.getNombreIdentificador());
          existente.setIdentificacion(new Identificacion(
              nuevo.getNroIdentificacion().contains("-") ? TipoDocumento.CUIT : TipoDocumento.DNI,
              nuevo.getNroIdentificacion()
          ));
          existente.setTelefono(nuevo.getTelefono());
          existente.registrarActividad();
          em.merge(existente);
        } else {
          em.persist(nuevo);
          em.flush(); // Obtenemos el ID generado para vincular el Usuario

          if (!usuariosExistentes.contains(email)) {
            ar.edu.utn.frba.dds.model.usuarios.Usuario usuario =
                new ar.edu.utn.frba.dds.model.usuarios.Usuario(
                    ar.edu.utn.frba.dds.model.usuarios.Rol.DONANTE, email, hashTemporal);
            usuario.setDominioId(nuevo.getId());
            em.persist(usuario);
            usuariosExistentes.add(email);
          }
          existentesPorMail.put(email, nuevo);
        }

        contador++;
        if (contador % 500 == 0) {
          em.flush();
          em.clear();
        }
      }

      em.getTransaction().commit();
    } catch (Exception e) {
      if (em.getTransaction().isActive()) {
        em.getTransaction().rollback();
      }
      throw new RuntimeException("Error en la importación masiva de donantes: " + e.getMessage(), e);
    }
  }
}