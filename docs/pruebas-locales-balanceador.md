# Pruebas Locales Con Balanceador

Esta prueba demuestra disponibilidad, balanceo de carga y tolerancia a fallos del servicio principal.

## 1. Levantar inventario

Ejecutar `inventario-service` normalmente en el puerto `8090`.

Verificar:

```http
GET http://localhost:8090/api/estado
```

## 2. Levantar ventas instancia 1

Ejecutar `ventas-service` normalmente en el puerto `8081`.

Verificar:

```http
GET http://localhost:8081/api/estado
```

Debe responder:

```json
{
  "service": "ventas-service",
  "instance": "ventas-local-1",
  "port": "8081",
  "status": "UP"
}
```

## 3. Levantar ventas instancia 2

Desde IntelliJ puedes duplicar la configuracion de ejecucion y agregar estos argumentos:

```text
--server.port=8082 --app.instance-name=ventas-local-2
```

Tambien puedes ejecutarlo por terminal:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8082 --app.instance-name=ventas-local-2"
```

Verificar:

```http
GET http://localhost:8082/api/estado
```

## 4. Configurar Nginx local

Usar el archivo:

```text
nginx/nginx-local.conf
```

El balanceador escuchara en:

```http
http://localhost:8080
```

Y distribuira solicitudes entre:

```text
http://localhost:8081
http://localhost:8082
```

## 5. Probar balanceo

Llamar varias veces:

```http
GET http://localhost:8080/api/estado
```

Debe alternar entre:

```text
ventas-local-1
ventas-local-2
```

## 6. Probar caida de una instancia

Apagar `ventas-service` en puerto `8081`.

Luego llamar:

```http
GET http://localhost:8080/api/estado
```

El sistema debe seguir respondiendo desde `ventas-local-2`.

## 7. Probar caida del servicio secundario

Apagar `inventario-service`.

Intentar registrar una venta:

```http
POST http://localhost:8080/api/ventas
Content-Type: application/json

{
  "productoId": 1,
  "cantidad": 1
}
```

La respuesta esperada es controlada:

```text
503 Service Unavailable
```

Esto demuestra timeout, manejo de excepciones y fallback controlado.
