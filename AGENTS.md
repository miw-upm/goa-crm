# Guía de estilo y arquitectura de goa-crm

`goa-crm` sigue la arquitectura de puertos y adaptadores de `goa-billing`. Las versiones y la configuración de Maven se consultan en el `pom.xml`.

## Arquitectura general

```text
Cliente -> goa-gateway -> goa-crm
                            └── MongoDB (goacrmdb)
```

Eureka registra las instancias y permite al gateway descubrir el servicio. En local, el gateway expone `/api/goa-crm/system` y CRM escucha en el puerto `8089`.

## Estructura

Paquetes bajo `src/main/java/es/upm/api`:

```text
adapter/
  in/resources/
    dtos/
    httperrors/
  out/
    crm/mongo/{phonecall,worktask}/
    engagement/feign/
    user/feign/
configurations/
domain/
  model/
    creation/
    criteria/
    external/
    validations/
  ports/out/
    crm/
    engagement/
    user/
  services/
```

Cada paquete vacío contiene un `empty.txt`. Al añadir el primer fichero del paquete, se retira el marcador.

## Entrada HTTP

`SystemResource` expone la información del servicio. Los recursos de llamadas, tareas y pendientes delegan en los servicios de dominio. Los DTO específicos de HTTP se ubican en `adapter.in.resources.dtos` y la traducción de excepciones en `httperrors`. `ResourceServerConfig` configura la autenticación y los recursos declaran los roles con `@PreAuthorize`.

## Dominio y puertos

- `PhoneCallService` identifica al cliente por el móvil completo al registrar la llamada. Un contacto nuevo requiere nombre. La dirección y el instante de inicio llegan en el alta; el servidor registra el final y el empleado autenticado.
- `Task` contiene tipo, descripción, prioridad, responsable, fechas y referencias opcionales de cliente y encargo. Puede crearse directamente o al registrar una llamada. `TaskFactory` construye la tarea y `TaskService` la consulta, edita, reasigna y completa por su ID.
- Los servicios acceden al exterior mediante interfaces de `domain.ports.out`. Los criterios de búsqueda se nombran con el sufijo `FindCriteria`.
- Las precondiciones se comprueban al inicio del método, en cuanto se dispone de los datos. Si fallan, se lanza la excepción y el flujo normal continúa fuera del bloque condicional.

## Adaptadores de salida

- `crm/mongo` agrupa los adaptadores y entidades de cada agregado. Los identificadores son `UUID` en el dominio y `String` en MongoDB. Todas las tareas se guardan en la colección de `TaskEntity`. Al registrar una llamada con tarea, primero se inserta la tarea y después la llamada con su `taskId`, sin transacción. `GET /phone-calls?taskId=…` permite localizar la llamada de origen.
- `user/feign` consulta clientes y empleados. `engagement/feign` consulta las hojas de encargo por ID y las abiertas de un cliente. Las entidades Mongo guardan solo los IDs externos. Los servicios resuelven esas referencias al leer, reutilizando cada resultado dentro de la petición.

## Pruebas

Bajo `src/test/java/es/upm/api`, las pruebas se organizan por dominio, recursos y adaptadores de persistencia. Las pruebas funcionales tienen su paquete `functionaltests`. Se mantienen los sufijos de billing: `*Test` para pruebas unitarias o de repositorio, `*IT` para integración y `*FT` para pruebas funcionales. Los recursos de prueba se sitúan en `src/test/resources`.
