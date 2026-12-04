package ar.edu.utn.frba.dds.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class DonanteDTO {

  private Long id;
  private String nombreIdentificador;
  private String tipoPersona;
  private String mail;
  private String telefono;
  private String medioPreferido;
  private String ultimaActividad;
  private String rubro;

  public String getTipoPersona() { return tipoPersona; }
  public String getMail() { return mail; }
  public String getTelefono() { return telefono; }
  public String getMedioPreferido() { return medioPreferido; }
  public String getUltimaActividad() { return ultimaActividad; }
  public String getRubro() { return rubro; }

  public void setTipoPersona(String tipoPersona) { this.tipoPersona = tipoPersona; }
  public void setMail(String mail) { this.mail = mail; }
  public void setTelefono(String telefono) { this.telefono = telefono; }
  public void setMedioPreferido(String medioPreferido) { this.medioPreferido = medioPreferido; }
  public void setUltimaActividad(String ultimaActividad) { this.ultimaActividad = ultimaActividad; }
  public void setRubro(String rubro) { this.rubro = rubro; }

  public Long getId() {
    return id;
  }

  public String getNombreIdentificador() {
    return nombreIdentificador;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public void setNombreIdentificador(String nombreIdentificador) {
    this.nombreIdentificador = nombreIdentificador;
  }

}
