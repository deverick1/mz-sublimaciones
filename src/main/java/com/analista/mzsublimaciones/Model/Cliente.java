package com.analista.mzsublimaciones.Model;


import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table (name = "clientes")
@Data
@NoArgsConstructor
@AllArgsConstructor

public class Cliente {
    
    
    @Id 
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    // atributos
    private int id;
    private String nombre;
    private String apellido;
    private int telefono;
    private String direccion;
   
}
