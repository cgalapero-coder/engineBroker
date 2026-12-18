# Contexto del proyecto `engineBroker`

Actualizado: 2026-12-18 (rama `feature/ASYNC_EXTRACTION`). Instantánea para
retomar el trabajo. El código, `src/main/resources/application.yml` y el
`README.md` son la fuente de verdad. Contexto global del sistema:
`automaticBroker/docs/context/PROJECT_CONTEXT.md`.

> Nota: hasta esta fecha este fichero contenía por error una copia del contexto
> de `manageDatabase`. El documento `chatgpt/ENGINEBROKER_CONTEXT.md` es de
> 2026-11-28 y describe la versión síncrona inicial.

## 1. Papel

engineBroker es el servicio de **IA local** de Automatic Broker. Lo usa BI para
dos cosas:

1. **Extraer instrumentos** del texto de una fuente (`/api/v1/instrument-extraction`).
2. **Investigar un instrumento** a partir de la evidencia que BI le entrega
   (`/api/v1/research`).

Solo simulación: no conecta con brokers ni envía órdenes. No sustituye
cálculos deterministas ni busca datos por su cuenta; si no hay evidencia, lo
dice en las incertidumbres.

## 2. Stack

Java 21, Spring Boot 4.1.2, Spring AI 2.0.2 con Ollama (`qwen3:8b` en local,
`OLLAMA_BASE_URL`, `OLLAMA_MODEL`), Spring Kafka. Puerto local 8092. Se
arranca desde IntelliJ con las variables de `mac.env`. Pruebas con
`./mvnw verify` (45 pruebas a 2026-12-18).

## 3. API

| Endpoint | Uso |
|---|---|
| `POST /api/v1/instrument-extraction/jobs` → `GET .../jobs/{jobKey}` | Extracción asíncrona (la que usa BI). Respuesta 202 y consulta periódica. |
| `POST /api/v1/instrument-extraction` | Extracción síncrona (pruebas). |
| `POST /api/v1/research/jobs` → `GET .../jobs/{jobKey}` | Investigación asíncrona (la que usa BI). |
| `POST /api/v1/research` | Investigación síncrona. |

La investigación acepta `evidence`, una lista de hasta 40 elementos
(`sourceId`, `sourceName`, `dataType`, `value`, `unit`, `currency`,
`observedAt`, `description`). BI envía:
- estadísticas (`STATISTIC`) de analyticsEngine;
- comparaciones ya calculadas ("BELOW the 50-day average by 7.18%");
- menciones web (`WEB_MENTION`).

El prompt (`prompts/instrument-research-system.md`) obliga a:
- no alterar los valores;
- usar las comparaciones dadas sin comparar números por su cuenta;
- separar FACT de INFERENCE.

## 4. Ejecución de la IA

- **Ollama atiende una llamada a la vez.** `AiCallGate` (semáforo justo,
  `AI_MAX_CONCURRENT_CALLS=1`) serializa la extracción y la investigación.
- **Límites por llamada.**
  - `AI_TIMEOUT` (300 s en local).
  - `num_predict`: `AI_EXTRACTION_NUM_PREDICT=4096`, `AI_RESEARCH_NUM_PREDICT=2048`.
    Se añadió tras una generación desbocada de más de 100.000 tokens que
    bloqueó el modelo.
  - Un timeout no detiene a Ollama: por eso los límites de tokens son
    imprescindibles.
- **Investigación.** Sin *thinking* y con el mismo `num_ctx` que la extracción
  (16384). Un tamaño distinto obliga a Ollama a recargar el modelo.
- **Colas.**
  - Extracción: `AI_EXTRACTION_CONCURRENCY`, `AI_EXTRACTION_MAX_QUEUED_JOBS`.
  - Investigación: `RESEARCH_JOB_CONCURRENCY`, `RESEARCH_MAX_QUEUED_JOBS`.
  - Con la cola llena responde un error reintentable; BI no gasta intento.
- **Los trabajos viven en memoria** (`*_JOB_RETENTION`, 24 h) y se pierden al
  reiniciar. BI lo tolera (`*_JOB_NOT_FOUND`) y vuelve a pedirlos.

## 5. Persistencia

Vía Kafka con manageDatabase (tópicos `MANAGEDATABASE_REQUEST_TOPIC` y
`MANAGEDATABASE_RESPONSE_TOPIC`), con el CRUD heredado: `histData` registra
cada investigación y `biData` la evidencia verificada. Los resultados
funcionales los guarda BI con sus operaciones de dominio.

## 6. Pendientes

- Persistir los trabajos para que sobrevivan a un reinicio.
- Valorar un modelo o servidor que admita llamadas concurrentes si el volumen
  crece.
- No usar servicios de pago (decisión vigente).
