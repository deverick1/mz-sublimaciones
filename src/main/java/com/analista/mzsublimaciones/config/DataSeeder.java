package com.analista.mzsublimaciones.config;

import com.analista.mzsublimaciones.Model.*;
import com.analista.mzsublimaciones.Repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@Profile("!prod")
public class DataSeeder implements CommandLineRunner {

    private final ClienteRepository clienteRepository;
    private final ProductoRepository productoRepository;
    private final InsumoRepository insumoRepository;
    private final PedidoRepository pedidoRepository;
    private final PagoRepository pagoRepository;

    public DataSeeder(
            ClienteRepository clienteRepository,
            ProductoRepository productoRepository,
            InsumoRepository insumoRepository,
            PedidoRepository pedidoRepository,
            PagoRepository pagoRepository
    ) {
        this.clienteRepository = clienteRepository;
        this.productoRepository = productoRepository;
        this.insumoRepository = insumoRepository;
        this.pedidoRepository = pedidoRepository;
        this.pagoRepository = pagoRepository;
    }

    @Override
    public void run(String... args) {
        if (clienteRepository.count() == 0) {
            Cliente c1 = clienteRepository.save(new Cliente(0, "María", "González", "3794-123456", "San Martín 145", "maria@gmail.com", LocalDate.of(2025, 1, 14)));
            Cliente c2 = clienteRepository.save(new Cliente(0, "Luis", "Pérez", "3794-654321", "Belgrano 78", "luis@gmail.com", LocalDate.of(2025, 2, 8)));
            Cliente c3 = clienteRepository.save(new Cliente(0, "Ana", "Ramírez", "3794-987654", "Rivadavia 300", "ana@gmail.com", LocalDate.of(2025, 3, 2)));
        }

        if (productoRepository.count() == 0) {
            productoRepository.save(new producto(0, 80, "Taza blanca personalizada", 1200, "Tazas", "Taza para logo o nombre"));
            productoRepository.save(new producto(0, 50, "Taza mágica", 1500, "Tazas", "Taza térmica con efecto color"));
            productoRepository.save(new producto(0, 35, "Set institucional", 2800, "Sets", "Set con logo para empresa"));
        }

        if (insumoRepository.count() == 0) {
            insumoRepository.saveAll(List.of(
                    new Insumo(0, "Tazas blancas 11oz", 120, 50, "unid", "Sublimación", 180, "Distribuidora Chaco"),
                    new Insumo(0, "Vinilo transfer", 25, 20, "rollos", "Sublimación", 420, "Print Supply"),
                    new Insumo(0, "Tinta de sublimación", 8, 10, "botellas", "Sublimación", 950, "InkLab"),
                    new Insumo(0, "Papeles A4 180gr", 50, 20, "pack", "Papelería", 220, "Papelería del Sur"),
                    new Insumo(0, "Envoltorios de regalo", 60, 25, "pack", "Papelería", 140, "Paper Box"),
                    new Insumo(0, "Cinta de embalaje", 30, 15, "rollos", "Papelería", 120, "Pack S.R.L.")
            ));
        }

        if (pedidoRepository.count() == 0) {
            List<Cliente> clientes = clienteRepository.findAll();
            List<producto> productos = productoRepository.findAll();

            if (!clientes.isEmpty() && !productos.isEmpty()) {
                Cliente c1 = clientes.get(0);
                Cliente c2 = clientes.size() > 1 ? clientes.get(1) : clientes.get(0);
                Cliente c3 = clientes.size() > 2 ? clientes.get(2) : clientes.get(0);

                producto p1 = productos.get(0);
                producto p2 = productos.size() > 1 ? productos.get(1) : productos.get(0);
                producto p3 = productos.size() > 2 ? productos.get(2) : productos.get(0);

                Pedido pedido1 = pedidoRepository.save(new Pedido(0, c1, p1, "Logo de la empresa", 25, LocalDate.of(2026, 9, 20), 30000, "pendiente", false));
                Pedido pedido2 = pedidoRepository.save(new Pedido(0, c2, p2, "Nombre y foto de mascota", 15, LocalDate.of(2026, 9, 18), 22500, "produccion", false));
                Pedido pedido3 = pedidoRepository.save(new Pedido(0, c3, p3, "Set con colores institucionales", 10, LocalDate.of(2026, 9, 12), 28000, "terminado", true));
                Pedido pedido4 = pedidoRepository.save(new Pedido(0, c1, p1, "Mini set para regalo", 8, LocalDate.of(2026, 9, 8), 9600, "entregado", true));

                if (pagoRepository.count() == 0) {
                    pagoRepository.saveAll(List.of(
                            new Pago(0, c1, pedido1, 15000, "Transferencia", LocalDate.of(2026, 9, 15)),
                            new Pago(0, c2, pedido2, 12000, "Efectivo", LocalDate.of(2026, 9, 16)),
                            new Pago(0, c3, pedido3, 28000, "Tarjeta débito", LocalDate.of(2026, 9, 10))
                    ));
                }
            }
        }
    }
}
