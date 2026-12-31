# Guía de estilo y arquitectura de goa-crm

`goa-crm` sigue la arquitectura de puertos y adaptadores de `goa-billing`. Las versiones y la configuración de Maven se consultan en el `pom.xml`.

## Responsabilidades arquitectónicas

Antes de editar, sigue la operación desde el consumidor hasta la persistencia. Identifica el microservicio dueño de la regla y reutiliza el caso de uso existente. Una regla debe tener una única implementación de referencia para todas las entradas. Angular presenta, recoge datos y puede anticipar errores. El servidor debe decidir y validar aunque se invoque directamente la API.

- **Resource y DTO** reciben la petición, aplican la seguridad HTTP, validan estructura y formato, convierten los datos y devuelven la respuesta. Delega el caso de uso. Mantén fuera de esta capa los cálculos, las decisiones de estado y la persistencia.
- **Service** coordina el caso de uso. Obtiene el actor y el estado vigente, comprueba los permisos sobre el recurso, invoca el modelo y coordina escrituras e integraciones. Si hay varios efectos, define cómo se manejan los fallos parciales y los reintentos.
- **Modelo de dominio** encapsula cálculos, valores de negocio predeterminados, invariantes y transiciones válidas. Sitúa las reglas entre varios objetos en una política o servicio de dominio cuando no pertenezcan a uno solo. Mantén las reglas puras independientes de HTTP, MongoDB y clientes externos.
- **Gateway o puerto de salida** expresa la operación que necesita el dominio en su propio vocabulario. El **adaptador** implementa consultas, persistencia, mapeos y llamadas externas. Puede ejecutar una escritura condicional para garantizar una regla definida por el dominio. Evita decidir la política en el repositorio, la entidad Mongo o el cliente remoto.

### Aplicación en goa-crm

- El modelo y las factorías de dominio definen fechas válidas, asignación, cierre, asociación con clientes y reglas de carpetas. Reutiliza las mismas condiciones para una tarea creada directamente o desde una llamada.
- El servicio resuelve las referencias de usuario y encargo, comprueba quién puede actuar y coordina las escrituras. Prueba qué ocurre si la segunda escritura falla. La interfaz puede sugerir opciones recibidas y mostrar los errores.
- CRM decide la vinculación de documentos con clientes y tareas. El almacenamiento técnico se delega mediante el puerto correspondiente.

## Comprobación antes de entregar

1. Comprueba que ninguna pantalla, DTO, plantilla o integración tenga que reproducir la regla. Reutiliza contratos compatibles. Justifica cualquier cambio de API o persistencia por una necesidad del caso de uso.
2. Para cambios de comportamiento, prueba la regla aislada y el caso de uso sin Angular. Cubre éxito, rechazo y límites relevantes. En actualizaciones, contrasta los datos recibidos con el estado guardado. Verifica que un rechazo no deje efectos indebidos.
3. Ejecuta las pruebas pertinentes del repositorio y revisa el diff. Informa de la capa responsable, la cobertura y las comprobaciones pendientes. Evita refactorizaciones o migraciones ajenas al encargo.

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
