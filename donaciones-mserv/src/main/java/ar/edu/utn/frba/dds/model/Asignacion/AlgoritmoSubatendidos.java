package ar.edu.utn.frba.dds.model.Asignacion;

import ar.edu.utn.frba.dds.model.Donaciones.DonacionSegmentada;
import ar.edu.utn.frba.dds.model.entidad.EntidadBeneficiaria;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public class AlgoritmoSubatendidos implements AlgoritmoAsignacion {

  private static final int MAXIMO_ENTIDADES = 10;

  @Override
  public String nombre() {
    return "SUBATENDIDOS";
  }

  @Override
  public List<EntidadBeneficiaria> obtenerRanking(DonacionSegmentada donacion, List<EntidadBeneficiaria> entidades) {

    return entidades.stream()
        .sorted(Comparator.comparingLong(this::cantidadDonaciones)
            .thenComparing(EntidadBeneficiaria::getId, Comparator.nullsLast(Comparator.naturalOrder())))
        .limit(MAXIMO_ENTIDADES)
        .toList();
  }

  public long cantidadDonaciones(EntidadBeneficiaria entidad) {
    LocalDate tresMesesAtras = LocalDate.now().minusMonths(3);
    return entidad.getDonacionesRecibidas().stream()
        .filter(don -> don.getFechaDeEntrega() != null
            && don.getFechaDeEntrega().isAfter(tresMesesAtras))
        .count();
  }

}
