-- =====================================================================
-- Sprint 2: Registro y seguimiento de solicitudes (RF-04 a RF-08)
-- Tablas según el DER físico (Figura 10) y las restricciones de la Tabla 15.
-- Ejecutar una sola vez en Supabase > SQL Editor. Es seguro repetirlo:
-- solo crea lo que todavía no existe.
-- =====================================================================

-- Catálogo de estados (Tabla 16)
CREATE TABLE IF NOT EXISTS estado_solicitud (
    id_estado    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre       VARCHAR(50)  NOT NULL UNIQUE,
    descripcion  VARCHAR(200),
    es_final     BOOLEAN      NOT NULL DEFAULT FALSE,
    activo       BOOLEAN      NOT NULL DEFAULT TRUE
);

INSERT INTO estado_solicitud (nombre, descripcion, es_final) VALUES
    ('PENDIENTE',  'Solicitud registrada, aún sin responsable.', FALSE),
    ('EN_PROCESO', 'Asignada a un responsable y en atención.', FALSE),
    ('OBSERVADA',  'Requiere que el estudiante subsane información o adjuntos.', FALSE),
    ('ATENDIDA',   'Atención concluida; pendiente de cierre formal.', FALSE),
    ('CERRADA',    'Trámite finalizado; no admite cambios.', TRUE)
ON CONFLICT (nombre) DO NOTHING;

-- Solicitud
CREATE TABLE IF NOT EXISTS solicitud (
    id_solicitud            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo_seguimiento      VARCHAR(20) NOT NULL UNIQUE,
    descripcion             TEXT        NOT NULL,
    fecha_registro          TIMESTAMP   NOT NULL DEFAULT NOW(),
    fecha_cierre            TIMESTAMP,
    id_usuario_solicitante  BIGINT      NOT NULL REFERENCES usuario (id_usuario) ON DELETE RESTRICT,
    id_tipo_solicitud       BIGINT      NOT NULL REFERENCES tipo_solicitud (id_tipo_solicitud) ON DELETE RESTRICT,
    id_estado_actual        BIGINT      NOT NULL REFERENCES estado_solicitud (id_estado) ON DELETE RESTRICT,
    id_usuario_responsable  BIGINT      REFERENCES usuario (id_usuario) ON DELETE RESTRICT,
    CONSTRAINT ck_solicitud_fechas CHECK (fecha_cierre IS NULL OR fecha_cierre >= fecha_registro)
);
CREATE INDEX IF NOT EXISTS idx_solicitud_estado      ON solicitud (id_estado_actual);
CREATE INDEX IF NOT EXISTS idx_solicitud_solicitante ON solicitud (id_usuario_solicitante);
CREATE INDEX IF NOT EXISTS idx_solicitud_responsable ON solicitud (id_usuario_responsable);
CREATE INDEX IF NOT EXISTS idx_solicitud_fecha       ON solicitud (fecha_registro);

-- Adjunto (RF-06: PDF, JPG o PNG de hasta 5 MB)
CREATE TABLE IF NOT EXISTS adjunto (
    id_adjunto        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_solicitud      BIGINT       NOT NULL REFERENCES solicitud (id_solicitud) ON DELETE RESTRICT,
    nombre_archivo    VARCHAR(255) NOT NULL,
    url_storage       TEXT         NOT NULL,
    tipo_archivo      VARCHAR(100) NOT NULL,
    tamano_bytes      BIGINT       NOT NULL,
    fecha_carga       TIMESTAMP    NOT NULL DEFAULT NOW(),
    id_usuario_carga  BIGINT       NOT NULL REFERENCES usuario (id_usuario) ON DELETE RESTRICT,
    CONSTRAINT ck_adjunto_tamano CHECK (tamano_bytes BETWEEN 1 AND 5242880),
    CONSTRAINT ck_adjunto_tipo   CHECK (tipo_archivo IN ('application/pdf', 'image/jpeg', 'image/png'))
);
CREATE INDEX IF NOT EXISTS idx_adjunto_solicitud ON adjunto (id_solicitud);

-- Observación (se usa en el Sprint 3)
CREATE TABLE IF NOT EXISTS observacion (
    id_observacion  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_solicitud    BIGINT    NOT NULL REFERENCES solicitud (id_solicitud) ON DELETE RESTRICT,
    id_usuario      BIGINT    NOT NULL REFERENCES usuario (id_usuario) ON DELETE RESTRICT,
    descripcion     TEXT      NOT NULL,
    fecha_registro  TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_observacion_solicitud ON observacion (id_solicitud);

-- Asignación o derivación (se usa en el Sprint 3)
CREATE TABLE IF NOT EXISTS asignacion_solicitud (
    id_asignacion       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_solicitud        BIGINT    NOT NULL REFERENCES solicitud (id_solicitud) ON DELETE RESTRICT,
    id_usuario_origen   BIGINT    NOT NULL REFERENCES usuario (id_usuario) ON DELETE RESTRICT,
    id_usuario_destino  BIGINT    NOT NULL REFERENCES usuario (id_usuario) ON DELETE RESTRICT,
    fecha_asignacion    TIMESTAMP NOT NULL DEFAULT NOW(),
    motivo              TEXT
);
CREATE INDEX IF NOT EXISTS idx_asignacion_solicitud ON asignacion_solicitud (id_solicitud);

-- Historial (trazabilidad de cada evento)
CREATE TABLE IF NOT EXISTS historial_solicitud (
    id_historial            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_solicitud            BIGINT      NOT NULL REFERENCES solicitud (id_solicitud) ON DELETE RESTRICT,
    tipo_evento             VARCHAR(30) NOT NULL,
    id_estado               BIGINT      NOT NULL REFERENCES estado_solicitud (id_estado) ON DELETE RESTRICT,
    id_usuario_responsable  BIGINT      NOT NULL REFERENCES usuario (id_usuario) ON DELETE RESTRICT,
    fecha_evento            TIMESTAMP   NOT NULL DEFAULT NOW(),
    observacion             TEXT,
    CONSTRAINT ck_historial_evento CHECK (tipo_evento IN
        ('REGISTRO', 'ASIGNACION', 'CAMBIO_ESTADO', 'OBSERVACION', 'ADJUNTO', 'CIERRE'))
);
CREATE INDEX IF NOT EXISTS idx_historial_solicitud ON historial_solicitud (id_solicitud, fecha_evento);

-- Verificación
SELECT nombre, es_final FROM estado_solicitud ORDER BY id_estado;
