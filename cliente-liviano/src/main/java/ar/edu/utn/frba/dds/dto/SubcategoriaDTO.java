package ar.edu.utn.frba.dds.dto;

public class SubcategoriaDTO {
    private String nombre;
    private String unidad;

    public SubcategoriaDTO(String nombre, String unidad){
        this.nombre=nombre;
        this.unidad=unidad;
    }

    public void setNombre(String nombre){
        this.nombre = nombre;
    }
    public void setUnidad(String unidad){
        this.unidad = unidad;
    }

    public String getNombre() {return this.nombre;}
    public String getUnidad() {return this.unidad;}

}
