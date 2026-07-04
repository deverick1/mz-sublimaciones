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
@Table(name = "productos")
@Data
@NoArgsConstructor
@AllArgsConstructor

public class producto {

    @Id
    @GeneratedValue (strategy = GenerationType.IDENTITY)
        //atributos
        private int id;
        private int stock;
        private String nombre;
        private double precio;
        private String categoria;
        private String descripcion;
}
