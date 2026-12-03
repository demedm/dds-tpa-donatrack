package ar.edu.utn.frba.dds.dto;

public class PeticionBorradorDTO {
    private Double cantidad;
    private String subclase;

    public PeticionBorradorDTO(String subclase, Double cantidad){
        this.cantidad = cantidad;
        this.subclase = subclase;
    }

    public String getSubclase(){
        return subclase;
    }

    public Double getCantidad(){
        return this.cantidad;
    }

    public int getCantidadEntera() {
        return cantidad != null ? cantidad.intValue() : 0;
    }
}
