package ar.edu.utn.frba.dds.model.importerdonantes;

import ar.edu.utn.frba.dds.model.donantes.*;
import ar.edu.utn.frba.dds.model.medioscontacto.Mail;
import ar.edu.utn.frba.dds.model.medioscontacto.Telefono;

import java.util.ArrayList;
import java.util.List;

public class ImporterParser {
  public List<Persona> parseCSVcontent(List<String[]> filas) {
    List<Persona> personas = new ArrayList<>();
    // TipoPersona,TipoDoc,Documento,Nombre/Razón Social,Email,Teléfono
    for (String[] fila : filas) {
      if (fila == null || fila.length < 6) continue;

      String tipoStr = fila[0].replace("\uFEFF", "").trim().toUpperCase();
      if ("TIPOPERSONA".equals(tipoStr)) continue; // Por si scanCSVFile(String) no salteó el header

      TipoPersona tipo = tipoStr.contains("HUMANA") ? TipoPersona.FISICA : TipoPersona.JURIDICA;
      TipoDocumento documento = fila[1].trim().contains("DNI") ? TipoDocumento.DNI : TipoDocumento.CUIT;

      Identificacion id = new Identificacion(documento, fila[2].trim());
      Mail mail = new Mail(fila[4].trim().toLowerCase());
      Telefono telefono = new Telefono(fila[5].trim());

      Persona persona = (tipo == TipoPersona.FISICA) ? new PersonaFisica() : new PersonaJuridica();
      persona.setNombreIdentificador(fila[3].trim());
      persona.setMail(mail);
      persona.setIdentificacion(id);
      persona.setTelefono(telefono);
      persona.setMedioPreferido(MedioPreferido.MAIL);

      personas.add(persona);
    }
    return personas;
  }
}