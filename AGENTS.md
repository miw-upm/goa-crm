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
    crm/mongo/{phonecall,documentrequest}/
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
- `WorkTaskService` admite tareas sin hoja de encargo. Cuando se asocia una, valida que esté abierta y corresponda al cliente. Las referencias externas se conservan como `UserSnapshot` y `EngagementSnapshot`.
- Una llamada puede contener una `WorkTask` de tipo «Llamada telefónica». Comparte el identificador, la fecha de registro, el cliente y la hoja de la llamada. Cada tarea contiene un `FollowUp`. `TaskService` reúne ambos orígenes para consultar, completar y reasignar pendientes. Se ordenan por prioridad y fecha de revisión. `FollowUpFactory` resuelve el responsable durante el alta y la reasignación.
- Los servicios acceden al exterior mediante interfaces de `domain.ports.out`. Los criterios de búsqueda se nombran con el sufijo `FindCriteria`.
- Las precondiciones se comprueban al inicio del método, en cuanto se dispone de los datos. Si fallan, se lanza la excepción y el flujo normal continúa fuera del bloque condicional.

## Adaptadores de salida

- `crm/mongo` agrupa los adaptadores y entidades de cada agregado. Los identificadores son `UUID` en el dominio y `String` en MongoDB. `FollowUpUpdates` aplica el cierre y la reasignación directamente al seguimiento embebido mediante actualizaciones condicionales.
- `user/feign` consulta clientes y empleados. `engagement/feign` consulta las hojas de encargo abiertas.

## Pruebas

Bajo `src/test/java/es/upm/api`, las pruebas se organizan por dominio, recursos y adaptadores de persistencia. Las pruebas funcionales tienen su paquete `functionaltests`. Se mantienen los sufijos de billing: `*Test` para pruebas unitarias o de repositorio, `*IT` para integración y `*FT` para pruebas funcionales. Los recursos de prueba se sitúan en `src/test/resources`.
