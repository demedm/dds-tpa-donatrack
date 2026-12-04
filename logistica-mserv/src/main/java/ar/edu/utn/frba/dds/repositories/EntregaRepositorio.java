package ar.edu.utn.frba.dds.repositories;

import ar.edu.utn.frba.dds.exceptions.EntregaNotFoundException;
import ar.edu.utn.frba.dds.model.Entrega;
import ar.edu.utn.frba.dds.model.EstadoEntrega;

import ar.edu.utn.frba.dds.model.accionesentregas.AccionesSobreEntregas;
import ar.edu.utn.frba.dds.model.accionesentregas.Notificar;
import ar.edu.utn.frba.dds.model.accionesentregas.NotificarAdmins;
import ar.edu.utn.frba.dds.scripts.dto.planificacion.DestinoDto;
import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;

import java.util.ArrayList;
import java.util.List;


public class EntregaRepositorio implements WithSimplePersistenceUnit {
  public static final EntregaRepositorio Instance = new EntregaRepositorio();
  private final List<AccionesSobreEntregas> observers = new ArrayList<>();

  public EntregaRepositorio() {
    observers.add(new NotificarAdmins());
    observers.add(new Notificar());
  }

  public void notificarInicioDeEntrega(Entrega entrega) {
    observers.forEach(o -> o.notificarInicioRuta(entrega));
  }

  public void notificarFalloDeEntrega(Entrega entrega) {
    observers.forEach(o -> o.notificarFalloEntrega(entrega));
  }

  public void registrar(Entrega entrega) {
    withTransaction(() -> entityManager().persist(entrega));
  }

  public void eliminarEntrega(Entrega entrega) {
    withTransaction(() -> entityManager().remove(entrega));
  }

  public Entrega actualizar(Entrega entrega) {
    return withTransaction(() -> entityManager().merge(entrega));
  }

  @SuppressWarnings("unchecked")
  public List<Entrega> mostrarTodos() {
    return entityManager()
            .createQuery("from Entrega", Entrega.class)
            .getResultList();
  }

  public Entrega buscarPorId(Long id) {
    Entrega entrega = entityManager().find(Entrega.class, id);
    if (entrega == null) {
      throw new EntregaNotFoundException(id);
    }
    return entrega;
  }

  @SuppressWarnings("unchecked")
  public List<Entrega> buscarEntregasDeEntidadBeneficiaria(Long idEntidad) {
    return entityManager()
            .createQuery("from Entrega e where e.entidadBeneficiaria.id = :id", Entrega.class)
            .setParameter("id", idEntidad)
            .getResultList();
  }

  @SuppressWarnings("unchecked")
  public List<Entrega> buscarEntregasConEstado(EstadoEntrega estado) {
    return entityManager()
            .createQuery("from Entrega e where e.estado = :estado", Entrega.class)
            .setParameter("estado", estado)
            .getResultList();
  }

  @SuppressWarnings("unchecked")
  public List<Entrega> buscarEntregasDeRuta(Long idRuta) {
    return entityManager()
        .createQuery("select r.entregas from Ruta r where r.id = :id")
        .setParameter("id", idRuta)
        .getResultList();
  }

  public EstadoEntrega buscarEstadoPorId(Long id) {
    return entityManager()
        .createQuery("select e.estado from Entrega e where e.id = :id", EstadoEntrega.class)
        .setParameter("id", id)
        .getSingleResult();
  }

  public List<Entrega> buscarEnTrasladoDeEntidad(Long idEntidad) {
    return entityManager()
            .createQuery("from Entrega e where e.entidadBeneficiaria.id = :id and e.estado = :estado", Entrega.class)
            .setParameter("id", idEntidad)
            .setParameter("estado", EstadoEntrega.EN_TRASLADO)
            .getResultList();
  }

  public Entrega buscarEntregaDeDonacion(Long donacionId) {
    Entrega resultado;
    try {
      resultado = entityManager()
          .createQuery("from Entrega e where e.donacionId = :id", Entrega.class)
          .setParameter("id", donacionId)
          .getSingleResult();
      return resultado;
    } catch (Exception e) {
      System.err.println(e.getMessage());
      return null;
    }
  }

}
