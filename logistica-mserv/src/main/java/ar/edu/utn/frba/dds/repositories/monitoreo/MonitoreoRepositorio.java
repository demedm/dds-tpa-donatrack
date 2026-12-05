package ar.edu.utn.frba.dds.repositories.monitoreo;

import ar.edu.utn.frba.dds.exceptions.CamionNotFoundException;
import ar.edu.utn.frba.dds.exceptions.DepositoNotFoundException;
import ar.edu.utn.frba.dds.model.Camion;
import ar.edu.utn.frba.dds.model.monitoreo.Deposito;
import ar.edu.utn.frba.dds.model.monitoreo.Ubicacion;
import ar.edu.utn.frba.dds.repositories.CamionRepositorio;
import com.google.protobuf.ProtocolStringList;
import com.monitoreoServiceGrpc.grpc.UbicacionCamionEvento;
import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class MonitoreoRepositorio implements WithSimplePersistenceUnit {
  public static final MonitoreoRepositorio Instance = new MonitoreoRepositorio();
  private final Set<Suscripcion> suscripciones = ConcurrentHashMap.newKeySet();
  private final Map<String, UbicacionCamionEvento> ultimasUbicaciones =
      new ConcurrentHashMap<>();

  public void suscribir(List<String> patentes, StreamObserver<UbicacionCamionEvento> observer) {
    Suscripcion suscripcion =
        new Suscripcion(Set.copyOf(patentes), observer);

    suscripciones.add(suscripcion);

    // se detecta cuando el cliente cierra la conexión.
    if (observer instanceof ServerCallStreamObserver<?> serverObserver) {
      serverObserver.setOnCancelHandler(() -> {
        suscripciones.remove(suscripcion);
      });
    }
  }

  // publicar una nueva ubicacion
  public void publicar(UbicacionCamionEvento ubicacion) {
    ultimasUbicaciones.put(
        ubicacion.getPatente(),
        ubicacion
    );

    for (Suscripcion suscripcion : suscripciones) {
      boolean recibeTodos = suscripcion.getPatentes().isEmpty();
      boolean estaSuscripto = suscripcion.getPatentes().contains(ubicacion.getPatente());

      if (recibeTodos || estaSuscripto) {
        if (!suscripcion.enviar(ubicacion)) {
          // el cliente se desconectó: se descarta para que no haga fallar las próximas ubicaciones
          suscripciones.remove(suscripcion);
          System.out.println("Suscripción de ubicaciones descartada: el cliente ya no escucha.");
        }
      }
    }
  }

  public void registrar(Deposito deposito) {
    withTransaction(()->entityManager().persist(deposito));
  }

  public void registrar(Ubicacion ubicacion) {
    withTransaction(() -> entityManager().persist(ubicacion));
  }

  public void eliminar(Deposito deposito) {
    withTransaction(()->entityManager().remove(deposito));
  }

  public Deposito buscarXid(Long id) {
    Deposito deposito = entityManager().find(Deposito.class,id);
    if (deposito == null){
      throw new DepositoNotFoundException(id);
    }
    return deposito;
  }

  public List<Deposito> mostrarTodosDepositos() {
    return entityManager()
        .createQuery("from Deposito", Deposito.class)
        .getResultList();
  }

  public List<Ubicacion> mostrarTodasLasUbicaciones() {
    return entityManager()
        .createQuery("from Ubicacion", Ubicacion.class)
        .getResultList();
  }

  public Deposito actualizar(Deposito deposito) {
    return withTransaction(()->entityManager().merge(deposito));
  }

  public Deposito guardar(Deposito deposito) {
    return withTransaction(() -> {
      Deposito guardado = entityManager().merge(deposito); // sirve para alta y para modificación
      entityManager().flush(); // asegura que el id esté generado

      if (guardado.isPrincipal()) {
        entityManager()
            .createQuery("update Deposito d set d.esPrincipal = false "
                + "where d.esPrincipal = true and d.id <> :id")
            .setParameter("id", guardado.getId())
            .executeUpdate();
      }
      return guardado;
    });
  }

  public Deposito buscarPrincipal() {
    return entityManager()
        .createQuery("from Deposito d where d.esPrincipal = true", Deposito.class)
        .getResultStream()
        .findFirst()
        .orElse(null);
  }

  public Ubicacion actualizar(Ubicacion ubicacion) {
    return withTransaction(() -> entityManager().merge(ubicacion));
  }

  public List<UbicacionCamionEvento> obtenerUltimasUbicaciones(List<String> patentes) {
    if (patentes == null || patentes.isEmpty()) {
      return new ArrayList<>(ultimasUbicaciones.values());
    }

    return patentes.stream()
        .map(ultimasUbicaciones::get)
        .filter(Objects::nonNull)
        .toList();
  }
}
