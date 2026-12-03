package ar.edu.utn.frba.dds.model.Asignacion;

import ar.edu.utn.frba.dds.model.Donaciones.DonacionSegmentada;
import ar.edu.utn.frba.dds.model.entidad.EntidadBeneficiaria;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

public class AlgoritmoDeCompatibilidad implements AlgoritmoAsignacion {

  private static final int MAXIMO_ENTIDADES = 10;

  @Override
  public String nombre() {
    return "COMPATIBILIDAD";
  }


  @Override
  public List<EntidadBeneficiaria> obtenerRanking(DonacionSegmentada donacion, List<EntidadBeneficiaria> entidades) {

    Comparator<EntidadBeneficiaria> porAprovechamiento = Comparator.comparing((EntidadBeneficiaria entidad) ->
        this.cantidadAprovechable(entidad,donacion))
        .reversed();

    return entidades.stream()
        .filter(entidad ->
            this.cantidadAprovechable(entidad,donacion).signum() > 0)
        .sorted(porAprovechamiento.thenComparing(EntidadBeneficiaria::getId, Comparator.nullsLast(Comparator.naturalOrder())))
        .limit(MAXIMO_ENTIDADES)
        .toList();
  }


  private BigDecimal cantidadAprovechable(EntidadBeneficiaria entidad, DonacionSegmentada donacion) {

    return entidad.faltanteDe(donacion.getSubcategoria().getDescripcion())
        .min(donacion.getCantidad());
  }

}
