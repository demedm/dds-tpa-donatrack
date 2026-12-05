package ar.edu.utn.frba.dds.model.donantes;

import java.util.Arrays;

public enum TipoEntidadJuridica {
  ONG,
  EMPRESA,
  INSTITUCION,
  GUBERNAMENTAL;

  public static TipoEntidadJuridica fromString(String value) {
    try {
      return TipoEntidadJuridica.valueOf(value.trim().toUpperCase());
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Valor inválido para TipoEntidadJuridica: '" + value);
    }
  }
}
