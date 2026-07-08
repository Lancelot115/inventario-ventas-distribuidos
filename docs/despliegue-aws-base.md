# Despliegue AWS Base

## Arquitectura propuesta

```text
Cliente/Postman
    |
EC2 Balanceador Nginx
    |
    |-- EC2 Ventas 1
    |-- EC2 Ventas 2
          |
          |-- EC2 Inventario
                 |
                 |-- MySQL Server con inventario_db y ventas_db
```

Para un trabajo academico tambien puedes usar un solo servidor MySQL con dos bases de datos:

```sql
CREATE DATABASE IF NOT EXISTS inventario_db;
CREATE DATABASE IF NOT EXISTS ventas_db;
```

## Puertos recomendados

| Componente | Puerto | Acceso |
|---|---:|---|
| Nginx balanceador | 80 | Publico |
| Ventas 1 | 8081 | Privado |
| Ventas 2 | 8081 | Privado |
| Inventario | 8090 | Privado |
| MySQL | 3306 | Privado |
| SSH | 22 | Solo tu IP |

## Variables a cambiar en AWS

En `ventas-service`, cambiar:

```properties
inventario.service.url=http://IP_PRIVADA_INVENTARIO:8090
```

En ambos servicios, cambiar la conexion MySQL:

```properties
spring.datasource.url=jdbc:mysql://IP_PRIVADA_MYSQL:3306/NOMBRE_DB?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
spring.datasource.username=USUARIO
spring.datasource.password=PASSWORD
```

## Nginx en AWS

Usar como base:

```text
nginx/nginx-aws.conf
```

Reemplazar:

```text
IP_PRIVADA_VENTAS_1
IP_PRIVADA_VENTAS_2
```

por las IP privadas de las instancias EC2 donde corre `ventas-service`.

## Comandos basicos en Ubuntu

Actualizar servidor:

```bash
sudo apt update
sudo apt upgrade -y
```

Instalar Java 21:

```bash
sudo apt install openjdk-21-jdk -y
java -version
```

Ejecutar un servicio:

```bash
java -jar ventas-service.jar --server.port=8081 --app.instance-name=ventas-aws-1
```

Ejecutar inventario:

```bash
java -jar inventario-service.jar --server.port=8090 --app.instance-name=inventario-aws
```

## Evidencias para la sustentacion

- Captura de instancias EC2 encendidas.
- Captura de Nginx respondiendo por puerto 80.
- `GET /api/estado` mostrando alternancia entre ventas 1 y ventas 2.
- Registro de venta funcionando.
- Servicio inventario apagado y respuesta controlada `503`.
- Una instancia ventas apagada y el balanceador respondiendo con la otra.
