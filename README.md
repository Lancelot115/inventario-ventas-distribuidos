# Sistema Distribuido de Inventario y Ventas

Proyecto base para el trabajo final de Sistemas Distribuidos.

Version base:

- Java 21
- Spring Boot 4.1.0
- Maven

## Arquitectura

- `ventas-service`: servicio principal.
- `inventario-service`: servicio secundario.
- MySQL: un mismo servidor con dos bases de datos logicas.
- REST: comunicacion distribuida entre ventas e inventario.

## Bases de datos

Ejecutar en MySQL:

```sql
CREATE DATABASE IF NOT EXISTS inventario_db;
CREATE DATABASE IF NOT EXISTS ventas_db;
```

## Ejecucion local

Inventario:

```bash
cd inventario-service
mvn spring-boot:run
```

Ventas, instancia 1:

```bash
cd ventas-service
mvn spring-boot:run
```

Ventas, instancia 2:

```bash
cd ventas-service
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8082 --app.instance-name=ventas-local-2"
```

## Endpoints principales

Inventario:

- `GET http://localhost:8090/api/estado`
- `GET http://localhost:8090/api/productos`
- `POST http://localhost:8090/api/productos`
- `PUT http://localhost:8090/api/productos/{id}`
- `DELETE http://localhost:8090/api/productos/{id}`
- `PUT http://localhost:8090/api/productos/{id}/descontar-stock`

Ventas:

- `GET http://localhost:8081/api/estado`
- `GET http://localhost:8081/api/ventas`
- `POST http://localhost:8081/api/ventas`
- `DELETE http://localhost:8081/api/ventas/{id}`

## Ejemplo para crear producto

```json
{
  "nombre": "Laptop Lenovo",
  "descripcion": "Laptop para oficina",
  "precioUnitario": 2500.00,
  "stock": 10
}
```

## Ejemplo para registrar venta

```json
{
  "productoId": 1,
  "cantidad": 2
}
```

## Prueba de tolerancia a fallos

1. Iniciar `inventario-service`.
2. Iniciar `ventas-service`.
3. Crear un producto en inventario.
4. Registrar una venta desde ventas.
5. Apagar `inventario-service`.
6. Intentar registrar otra venta.
7. El sistema debe responder con error controlado `503 Service Unavailable`.

Esto demuestra timeout, manejo de excepciones y respuesta controlada ante caida del servicio secundario.

## Balanceador local

Se agrego configuracion de Nginx para pruebas locales:

```text
nginx/nginx-local.conf
```

Guia:

```text
docs/pruebas-locales-balanceador.md
```

## Despliegue AWS

Guia base:

```text
docs/despliegue-aws-base.md
```
