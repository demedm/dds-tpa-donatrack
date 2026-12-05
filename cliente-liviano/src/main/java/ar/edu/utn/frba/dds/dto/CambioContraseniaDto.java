package ar.edu.utn.frba.dds.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class CambioContraseniaDto {
  public String viejaContrasenia;
  public String nuevaContrasenia;
}
