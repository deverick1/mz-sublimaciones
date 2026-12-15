-- =====================================================================
-- V17 — Notificaciones in-app al cliente por cambio de estado de pedido
-- =====================================================================

CREATE TABLE IF NOT EXISTS notificaciones_cliente (
    id BIGINT NOT NULL AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,
    pedido_id INT NULL,
    numero_pedido VARCHAR(40) NOT NULL,
    estado_anterior VARCHAR(32) NULL,
    estado_nuevo VARCHAR(32) NOT NULL,
    titulo VARCHAR(140) NOT NULL,
    mensaje VARCHAR(320) NOT NULL,
    leida BIT(1) NOT NULL DEFAULT b'0',
    fecha_creacion DATETIME NOT NULL,
    fecha_lectura DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_notif_cliente_usuario_leida_fecha (usuario_id, leida, fecha_creacion),
    KEY idx_notif_cliente_pedido (pedido_id),
    CONSTRAINT fk_notif_cliente_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE,
    CONSTRAINT fk_notif_cliente_pedido
        FOREIGN KEY (pedido_id) REFERENCES pedidos(id) ON DELETE SET NULL
);
