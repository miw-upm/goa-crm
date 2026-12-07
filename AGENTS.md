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
    crm/mongo/phonecall/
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

`SystemResource` expone la información del servicio. Los futuros recursos de llamadas usarán el sufijo `Resource` y delegarán los casos de uso en `domain.services`. Los DTO específicos de HTTP se ubican en `adapter.in.resources.dtos` y la traducción de excepciones a respuestas HTTP en `httperrors`. Las reglas de acceso residen en `ResourceServerConfig`.

## Dominio y puertos

El modelo actual contiene `PhoneCall`, `CallDirection` y `CallReason`. `PhoneCall` conserva el teléfono y el resumen de la conversación. La hora se puede corregir al registrar una llamada anterior. El empleado que la atendió se representa mediante `handledBy`; el alta deberá obtenerlo del usuario autenticado.

`domain.model.external` contiene `UserSnapshot` y `EngagementSnapshot`. Las relaciones con el cliente y con la hoja de encargo son opcionales para poder registrar primeras llamadas.

Los servicios coordinan los casos de uso mediante interfaces de `domain.ports.out`. Los criterios de búsqueda se nombran con el sufijo `FindCriteria`.

## Adaptadores de salida previstos

- `crm/mongo/phonecall` agrupará el adaptador de persistencia, la entidad y el repositorio de llamadas. Como en billing, el identificador es `UUID` en el dominio y se guardará como `String` en MongoDB. Los importes usan `BigDecimal` en el dominio y se persisten como `Decimal128` en MongoDB.
- `user/feign` implementará el puerto de consulta de clientes, incluida la búsqueda por fragmento de móvil.
- `engagement/feign` implementará el puerto de consulta de hojas de encargo.

Estos paquetes están reservados para el siguiente incremento. La primera entrega contiene el modelo de llamadas y el arranque técnico.

## Pruebas

Bajo `src/test/java/es/upm/api`, las pruebas se organizan por dominio, recursos y adaptadores de persistencia. Las pruebas funcionales tienen su paquete `functionaltests`. Se mantienen los sufijos de billing: `*Test` para pruebas unitarias o de repositorio, `*IT` para integración y `*FT` para pruebas funcionales. Los recursos de prueba se sitúan en `src/test/resources`.
