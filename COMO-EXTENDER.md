# Cómo extender: seguro de desempleo opcional (Anexo E)

Guía paso a paso para agregar el seguro de desempleo sin ayuda. Sigue los pasos en orden: después de cada uno, el código de producción debe compilar (`.\gradlew.bat compileJava`, desde `prueba/`).

> **Ojo con las pruebas existentes.** Los pasos 2, 4 y 7 agregan un componente a records que las pruebas construyen directamente (`ParametrosLibranza`, `SolicitudCredito`, `RadicarSolicitudComando`). Después de cada uno, `.\gradlew.bat compileTestJava` fallará en `src/test/.../fixtures/DatosPrueba.java`, `domain/model/libranza/SimuladorLibranzaTest.java` y `application/usecase/solicitud/RadicarSolicitudUseCaseTest.java`. Es lo esperado: agrega el valor nuevo en esos constructores (la tasa `new BigDecimal("1.20")` o `false`) antes de seguir.

## Qué pide el negocio

| Regla (Anexo E) | Cómo se traduce |
|---|---|
| El asociado **puede elegir** el seguro al radicar | Campo opcional `seguro_desempleo` (true/false) en el cuerpo del POST. Si no viene, vale `false`. |
| Tasa **1,20 por mil mensual** sobre el monto | `valor = monto × 1,20 ÷ 1000`, redondeado a peso entero con `HALF_UP` (igual que el seguro de vida). |
| Solo contrato **INDEFINIDO**; con **FIJO se rechaza** | Si lo eligió y el contrato es FIJO → **422** con un código nuevo, `SEGURO_DESEMPLEO_NO_APLICA`. |
| Se suma a la cuota total y **cuenta para el compromiso** | No hay que tocar el cálculo: `SimuladorLibranza` ya suma todos los seguros antes de calcular el compromiso. |

**Ejemplo para verificar (el del Anexo C, eligiendo el seguro):** 20.000.000 a 36 meses, PAG-02, contrato INDEFINIDO.

| Concepto | Hoy | Con desempleo |
|---|---|---|
| `seguros` | `{VIDA_DEUDOR: 7000}` | `{VIDA_DEUDOR: 7000, DESEMPLEO: 24000}` |
| `cuota_total` | 724.042 | **748.042** |
| `total_a_pagar` | 26.065.512 | **26.929.512** |
| `compromiso` | 0,3986 | **0,4043** (pasa el 40 %) |
| `advertencias` | `[]` | **`[COMPROMISO_ALTO]`** |

Este ejemplo demuestra que el seguro cuenta para el compromiso: con él, el mismo asociado ya cae en alerta.

## Por qué es fácil

Los seguros siguen el patrón **Strategy** (ADR-015). Cada seguro es una clase que implementa `ReglaSeguro`:

```java
public interface ReglaSeguro {
    Optional<Seguro> aplicar(SolicitudCredito solicitud);  // vacío = este seguro no aplica
}
```

Spring junta todos los beans `ReglaSeguro` en una lista y se la entrega a `SimuladorLibranza`, que los suma. **Agregar un seguro es agregar una clase; el simulador no cambia.** Tómalo como modelo: `domain/model/seguro/SeguroVidaDeudor.java`.

Rutas: el código está en `prueba/src/main/java/com/ias/prueba/` y las pruebas en `prueba/src/test/java/com/ias/prueba/`.

## Pasos

### 1. Registrar la decisión
Crea `docs/adr/ADR-0NN-seguro-desempleo.md` con la plantilla del Anexo F. Decide y registra: el nombre del código de rechazo (`SEGURO_DESEMPLEO_NO_APLICA`), que FIJO responde 422 (es una regla de negocio, no un dato mal escrito) y que el campo es opcional con `false` por defecto.

### 2. Configuración
`prueba/src/main/resources/application.yml`, dentro de `libranza:`, debajo de `seguro_vida_deudor_por_mil_mensual`:

```yaml
  seguro_desempleo_por_mil_mensual: 1.20
```

- `infrastructure/config/LibranzaProperties.java`: agrega el componente `BigDecimal seguroDesempleoPorMilMensual` al record (Spring une `seguro_desempleo_por_mil_mensual` con ese nombre).
- `domain/model/libranza/ParametrosLibranza.java`: agrega `BigDecimal seguroDesempleoPorMil` y su `Objects.requireNonNull` en el constructor.
- `infrastructure/config/LibranzaConfig.java`, método `parametrosLibranza`: pásale `p.seguroDesempleoPorMilMensual()`.

> Nunca escribas el 1,20 en el código de producción: es un parámetro del producto y vive en la configuración. Las pruebas que construyen `ParametrosLibranza` (`DatosPrueba.java`) sí deben recibirlo: corrígelas ahora (ver el aviso del inicio).

### 3. Dominio: tipo de seguro y código de rechazo
- `domain/model/seguro/TipoSeguro.java`: agrega `DESEMPLEO`.
- `domain/model/libranza/CodigoRechazo.java`: agrega `SEGURO_DESEMPLEO_NO_APLICA`.

### 4. Dominio: la solicitud lleva la elección
`domain/model/solicitud/SolicitudCredito.java`: agrega `boolean seguroDesempleo` como último componente del record.

El compilador te marcará los lugares que crean `SolicitudCredito`: hoy es `RadicarSolicitudComando.solicitudCredito(...)` y las pruebas. Arréglalos pasando el valor (en las pruebas existentes, `false`).

### 5. Dominio: la regla nueva
Crea `domain/model/seguro/SeguroDesempleo.java`, copiando la forma de `SeguroVidaDeudor`:

```java
/** Anexo E: seguro de desempleo opcional, solo para contrato INDEFINIDO. */
public final class SeguroDesempleo implements ReglaSeguro {

    private static final BigDecimal MIL = BigDecimal.valueOf(1000);
    private final BigDecimal porMilMensual;

    public SeguroDesempleo(BigDecimal porMilMensual) {
        this.porMilMensual = Objects.requireNonNull(porMilMensual, "porMilMensual");
    }

    @Override
    public Optional<Seguro> aplicar(SolicitudCredito solicitud) {
        if (!solicitud.seguroDesempleo()) {
            return Optional.empty();
        }
        if (solicitud.datos().tipoContrato() != TipoContrato.INDEFINIDO) {
            throw new ReglaNegocioException(CodigoRechazo.SEGURO_DESEMPLEO_NO_APLICA,
                    "El seguro de desempleo solo aplica a contratos a término indefinido");
        }
        long valor = BigDecimal.valueOf(solicitud.monto())
                .multiply(porMilMensual)
                .divide(MIL, 0, RoundingMode.HALF_UP)
                .longValueExact();
        return Optional.of(new Seguro(TipoSeguro.DESEMPLEO, valor));
    }
}
```

`ReglaNegocioException(CodigoRechazo codigo, String detalle)` está en `domain/exception/`. Ese 422 ya sale solo: `GlobalExceptionHandler` convierte cualquier `ReglaNegocioException` en `{codigo, detalle}`.

### 6. Registrar el bean
`infrastructure/config/LibranzaConfig.java`, junto a `seguroVidaDeudor`:

```java
@Bean
public ReglaSeguro seguroDesempleo(ParametrosLibranza parametros) {
    return new SeguroDesempleo(parametros.seguroDesempleoPorMil());
}
```

No toques `simuladorLibranza(...)`: recibe `List<ReglaSeguro>` y Spring agrega el nuevo bean solo.

### 7. Entrada REST
- `infrastructure/entrypoints/web/solicitud/dto/in/RadicarSolicitudRequest.java`: agrega `Boolean seguroDesempleo` (sin `@NotNull`, porque es opcional). Con `@JsonNaming` en snake_case, el JSON es `"seguro_desempleo": true`.
- `application/usecase/solicitud/RadicarSolicitudComando.java`: agrega `boolean seguroDesempleo` y pásalo en `solicitudCredito(fecha)`.
- `infrastructure/entrypoints/web/solicitud/mapper/SolicitudRestMapper.java`, método `aComando`: pasa `Boolean.TRUE.equals(request.seguroDesempleo())`. Así un `null` se vuelve `false`, sin `NullPointerException`.

La salida no necesita cambios: `aSeguros(...)` ya convierte la lista en `{"VIDA_DEUDOR": 7000, "DESEMPLEO": 24000}`.

### 8. Persistencia
Crea `prueba/src/main/resources/db/migration/V3__seguro_desempleo.sql`. **Nunca edites V1 ni V2**: Flyway ya los aplicó y fallaría al validar.

```sql
ALTER TABLE solicitud ADD COLUMN seguro_desempleo BIGINT NOT NULL DEFAULT 0;
```

El `DEFAULT 0` deja bien las solicitudes antiguas.

- `infrastructure/drivenadapters/r2dbc/solicitud/SolicitudEntity.java`: agrega `@Column("seguro_desempleo") long seguroDesempleo` junto a `seguroVidaDeudor`.
- `infrastructure/drivenadapters/r2dbc/solicitud/mapper/SolicitudPersistenceMapper.java`:
  - En `aEntidad`, guarda el valor del seguro `DESEMPLEO` (generaliza `valorSeguroVida` a `valorSeguro(seguros, TipoSeguro tipo)`).
  - En `aOferta`, arma la lista con `VIDA_DEUDOR` y agrega `DESEMPLEO` **solo si el valor es mayor que 0**, para que una solicitud sin el seguro siga mostrando únicamente `VIDA_DEUDOR`.

Así la consulta (`GET /solicitudes/{id}`) muestra el seguro que se radicó.

### 9. Pruebas
Usa el patrón de las pruebas existentes (nombres `dado_cuando_entonces`, sin `@SpringBootTest`):

| Clase de prueba | Dado / Cuando / Entonces |
|---|---|
| `SeguroDesempleoTest` (nueva) | Dado 20.000.000, INDEFINIDO y elegido → `DESEMPLEO` 24.000 |
| | Dado que no lo eligió → `Optional.empty()` |
| | Dado FIJO y elegido → `ReglaNegocioException` con `SEGURO_DESEMPLEO_NO_APLICA` |
| | Dado FIJO y no elegido → `Optional.empty()` (no se rechaza) |
| `SimuladorLibranzaTest` | Con las dos reglas y el ejemplo de esta guía → cuota total 748.042, compromiso 0,4043 y `COMPROMISO_ALTO` |
| | Sin elegirlo → exactamente los valores de hoy (724.042): prueba de no regresión |
| Prueba del controller | `"seguro_desempleo": true` → 201 con `seguros.DESEMPLEO`; sin el campo → 201 igual que hoy |
| Prueba del mapper de persistencia | Ida y vuelta con y sin desempleo |

### 10. Verificar
```powershell
cd prueba
.\gradlew.bat test        # todas las pruebas deben pasar, las viejas incluidas
.\gradlew.bat bootRun     # aplica V3; revisa en el log "Migrating schema `app` to version 3"
```

Haz un POST con el ejemplo y `"seguro_desempleo": true` y compara con la tabla del inicio. Luego actualiza el `README.md` (campo nuevo en el ejemplo del POST) y haz commits pequeños, por ejemplo `feat(dominio): seguro de desempleo opcional (Anexo E)`.

## Errores típicos

| Síntoma | Causa |
|---|---|
| La app no arranca: `porMilMensual` o `seguroDesempleoPorMil` es null | Falta la línea en `application.yml` o el nombre no coincide |
| `Validate failed: Migration checksum mismatch` | Se editó V1 o V2 en lugar de crear V3 |
| El seguro no aparece en la respuesta | Falta el `@Bean` del paso 6 |
| La consulta de una solicitud vieja muestra `DESEMPLEO: 0` | Falta el filtro "solo si es mayor que 0" del paso 8 |
| Un FIJO que **no** lo eligió recibe 422 | El orden de los `if` del paso 5 está invertido |
