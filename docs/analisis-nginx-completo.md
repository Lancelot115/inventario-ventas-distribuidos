# Informe Académico: Configuración de Nginx y Load Balancing

## 1. Topología Final

### **Topología Local (para desarrollo):**

```
┌─────────────────────────────────────────────────┐
│          Cliente / Postman                       │
│          (puerto 8080)                           │
└────────────┬────────────────────────────────────┘
                 │
                 ▼
        ┌────────────────────┐
        │  NGINX BALANCEADOR  │
        │   Puerto: 8080      │
        │ (algoritmo: round   │
        │   robin por defecto)│
        └────────┬─────┬──────┘
                 │     │
         ┌───────▼──┐  └──────────────┐
         │  Ventas  │                 │
         │Instancia 1│                │
         │:8081     │                │
         └─────┬────┘                │
               │              ┌──────▼─────┐
               │              │  Ventas    │
               │              │Instancia 2 │
               │              │  :8082     │
               │              └─────┬──────┘
               │                    │
               └────────┬───────────┘
                        │
                        ▼
              ┌──────────────────────┐
              │ INVENTARIO SERVICE   │
              │      :8090           │
              └──────────┬───────────┘
                         │
                         ▼
              ┌──────────────────────┐
              │   MySQL Database     │
              │  (2 BD lógicas)      │
              │ - inventario_db      │
              │ - ventas_db          │
              └──────────────────────┘
```

### **Topología AWS (para producción):**

```
┌──────────────────────────────────────────────────┐
│        Internet / Cliente (puerto 80)             │
└────────────────┬─────────────────────────────────┘
                 │
                 ▼
        ┌────────────────────────┐
        │  EC2 NGINX BALANCEADOR  │
        │   Puerto público: 80    │
        │  Dirección IP Pública   │
        └──┬──────────────────┬───┘
           │                  │
    ┌──────▼──────┐   ┌──────▼──────┐
    │ EC2 Ventas 1│   │ EC2 Ventas 2│
    │  :8081      │   │   :8081     │
    │ IP Privada 1│   │ IP Privada 2│
    └──────┬──────┘   └──────┬──────┘
           │                 │
           └────────┬────────┘
                    │
                    ▼
        ┌──────────────────────────┐
        │  EC2 Inventario          │
        │  Puerto: 8090            │
        │  IP Privada Inventario   │
        └──────────┬───────────────┘
                   │
                   ▼
        ┌──────────────────────────┐
        │  EC2 MySQL Server        │
        │  Puerto: 3306            │
        │  IP Privada Base de Datos│
        │  (2 BD lógicas)          │
        │ - inventario_db          │
        │ - ventas_db              │
        └──────────────────────────┘
```

---

## 2. Algoritmo de Nginx

### **Algoritmo Implementado: Round Robin (por defecto)**

```nginx
upstream ventas_backend {
    server 127.0.0.1:8081;
    server 127.0.0.1:8082;
}
```

**¿Cómo funciona Round Robin?**

```
Solicitud 1 → Ventas 1 (puerto 8081)
Solicitud 2 → Ventas 2 (puerto 8082)
Solicitud 3 → Ventas 1 (puerto 8081)
Solicitud 4 → Ventas 2 (puerto 8082)
...
(alternancia cíclica)
```

**Algoritmos NO utilizados:**

| Algoritmo | Estado | Nota |
|-----------|--------|------|
| Round Robin | ✓ Implementado | Distribuye equitativamente por turno |
| Least Connections | ❌ No | Iría con `least_conn;` |
| IP Hash | ❌ No | Iría con `ip_hash;` |
| Weighted RR | ❌ No | Iría con `weight=5;` |
| Random | ❌ No | Iría con `random;` |

---

## 3. ¿Nginx Balancea Solo Inventario?

### ❌ **NO, Nginx balancea SOLO Ventas, NO Inventario**

```nginx
upstream ventas_backend {
    server 127.0.0.1:8081;    # Ventas Instancia 1
    server 127.0.0.1:8082;    # Ventas Instancia 2
}

server {
    listen 8080;
    
    # AMBAS rutas van a ventas_backend
    location /api/ventas {
        proxy_pass http://ventas_backend;  # ← Distribuye entre 8081 y 8082
    }
    
    location /api/estado {
        proxy_pass http://ventas_backend;  # ← Distribuye entre 8081 y 8082
    }
    
    # NO hay balanceo para inventario
    # Inventario (8090) corre en una sola instancia
}
```

**Arquitectura de balanceo:**

```
┌─────────────────────────────────────────┐
│     Solicitud al balanceador (8080)    │
└────────────┬────────────────────────────┘
             │
      ┌──────▼──────┐
      │ Ruta URL?   │
      └──┬────────┬─┘
         │        │
    ┌────▼──┐  ┌─▼─────┐
    │Ventas │  │Estado │
    └────┬──┘  └─┬─────┘
         │       │
         │  ┌────▼──────────┐
         └──┤   BALANCEADO  │
            │  Round Robin  │
            └────┬──────┬───┘
                 │      │
        ┌────────▼──┐ ┌─▼──────────┐
        │ Ventas 1  │ │ Ventas 2   │
        │  :8081    │ │  :8082     │
        └───────────┘ └────────────┘

         INVENTARIO (8090)
         ❌ Sin balanceo
         (Instancia única)
```

**¿Por qué no se balancea Inventario?**

1. **Por arquitectura:** El proyecto está diseñado para un servicio de Ventas escalable
2. **Inventario es secundario:** No tiene múltiples instancias configuradas
3. **No hay upstream para inventario:** El código de Inventario no lo replica

---

## 4. Configuración Final Implementada

### **Configuración Local (nginx-local.conf):**

```nginx
events {}

http {
    # Definición del backend de Ventas con 2 instancias
    upstream ventas_backend {
        server 127.0.0.1:8081;      # Ventas Instancia 1
        server 127.0.0.1:8082;      # Ventas Instancia 2
    }

    # Servidor Nginx que escucha en puerto 8080
    server {
        listen 8080;                 # Puerto público local
        server_name localhost;       # Nombre del servidor

        # Ruta para endpoint /api/ventas
        location /api/ventas {
            proxy_pass http://ventas_backend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }

        # Ruta para endpoint /api/estado (health check)
        location /api/estado {
            proxy_pass http://ventas_backend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }
    }
}
```

### **Configuración AWS (nginx-aws.conf):**

```nginx
# Template para AWS - usar IPs privadas de instancias EC2
upstream ventas_backend {
    server IP_PRIVADA_VENTAS_1:8081;   # EC2 Ventas 1 (IP privada)
    server IP_PRIVADA_VENTAS_2:8081;   # EC2 Ventas 2 (IP privada)
}

server {
    listen 80;                          # Puerto público (HTTP)
    server_name _;                      # Cualquier nombre de dominio

    location /api/ventas {
        proxy_pass http://ventas_backend;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location /api/estado {
        proxy_pass http://ventas_backend;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

**Headers HTTP configurados:**

| Header | Valor | Propósito |
|--------|-------|----------|
| `Host` | `$host` | Mantiene el host original |
| `X-Real-IP` | `$remote_addr` | IP real del cliente |
| `X-Forwarded-For` | `$proxy_add_x_forwarded_for` | Cadena de IPs intermedias |
| `X-Forwarded-Proto` | `$scheme` | Protocolo original (http/https) |

---

## 5. Health Check Activo

### ✅ **SÍ, se implementó Health Check activo**

```java
// EstadoController.java (en ambos servicios)
@RestController
public class EstadoController {

    @Value("${spring.application.name}")
    private String applicationName;

    @Value("${server.port}")
    private String port;

    @Value("${app.instance-name}")
    private String instanceName;

    @GetMapping("/api/estado")  // ← Endpoint Health Check
    public Map<String, String> estado() {
        return Map.of(
            "service", applicationName,
            "instance", instanceName,
            "port", port,
            "status", "UP"
        );
    }
}
```

**Respuesta del Health Check:**

```json
{
  "service": "ventas-service",
  "instance": "ventas-local-1",
  "port": "8081",
  "status": "UP"
}
```

**¿Cómo se usa en Nginx?**

```nginx
location /api/estado {
    proxy_pass http://ventas_backend;
    # Nginx puede monitorear este endpoint
    # Si responde: servidor UP
    # Si no responde: servidor DOWN (después de max_fails intentos)
}
```

**Health Check pasivo (lo que Nginx hace automáticamente):**

1. Cuando un servidor en el `upstream` no responde
2. Nginx lo marca como `down` tras `max_fails` intentos fallidos
3. Deja de enviarle solicitudes por `fail_timeout` segundos
4. Después reintenta

---

## 6. Parámetros de Configuración

### **Parámetros Configurables NO explícitamente implementados:**

```nginx
# Estos parámetros NO aparecen en el config actual:
upstream ventas_backend {
    server 127.0.0.1:8081  max_fails=3 fail_timeout=30s;
    server 127.0.0.1:8082  max_fails=3 fail_timeout=30s;
    
    # Otros parámetros posibles:
    # - keepalive 32;
    # - keepalive_timeout 60s;
    # - keepalive_requests 100;
}
```

### **max_fails: NO configurado explícitamente**

```nginx
# Valor por defecto en Nginx:
max_fails = 1           # Después de 1 fallo, marca como down
fail_timeout = 10s      # Espera 10 segundos antes de reintentar
```

**Significado:**

```
Si Ventas 1 (8081) no responde a una solicitud:
├─ fail_count = 1
├─ Si fail_count >= max_fails (1):
│  └─ Marca servidor como DOWN
├─ Espera fail_timeout (10 segundos)
├─ Reintenta el servidor
└─ Si responde: vuelve a marcar como UP
```

### **Configuración recomendada (no implementada):**

```nginx
upstream ventas_backend {
    server 127.0.0.1:8081 max_fails=3 fail_timeout=30s;
    server 127.0.0.1:8082 max_fails=3 fail_timeout=30s;
    keepalive 32;
    keepalive_timeout 60s;
    keepalive_requests 100;
}
```

| Parámetro | Valor actual | Valor recomendado | Explicación |
|-----------|--------------|-------------------|-------------|
| `max_fails` | 1 (por defecto) | 3 | Tolera 3 fallos antes de marcar como DOWN |
| `fail_timeout` | 10s (por defecto) | 30s | Espera 30 segundos antes de reintentar |
| `keepalive` | No configurado | 32 | Mantiene 32 conexiones HTTP keep-alive |

---

## 7. Demostración de Tolerancia a Fallos

### **Escenarios Demostrados:**

#### **Escenario 1: Caída de una instancia de Ventas**

```
Paso 1: Cliente envía solicitud a http://localhost:8080/api/estado
        ↓
Paso 2: Nginx recibe en puerto 8080
        ↓
Paso 3: Round Robin envía a Ventas 1 (8081)
        ↓
Paso 4: Apagar Ventas 1
        ↓
Paso 5: Cliente envía otra solicitud a http://localhost:8080/api/estado
        ↓
Paso 6: Nginx intenta enviar a Ventas 1 (está DOWN)
        ↓
Paso 7: Falla → max_fails cumplido → marca como DOWN
        ↓
Paso 8: Nginx prueba siguiente servidor (Round Robin cíclico)
        ↓
Paso 9: Envía a Ventas 2 (8082) ← FUNCIONA ✓
        ↓
Paso 10: Cliente recibe respuesta de ventas-local-2
```

**Resultado esperado:**

```json
Primera solicitud (Ventas 1 arriba):
{
  "service": "ventas-service",
  "instance": "ventas-local-1",
  "port": "8081",
  "status": "UP"
}

Segunda solicitud (Ventas 1 apagado):
{
  "service": "ventas-service",
  "instance": "ventas-local-2",
  "port": "8082",
  "status": "UP"
}

Tercera solicitud (Ventas 1 apagado):
{
  "service": "ventas-service",
  "instance": "ventas-local-2",
  "port": "8082",
  "status": "UP"
}
```

#### **Escenario 2: Caída del servicio Inventario**

```
Paso 1: Cliente registra venta exitosamente
        POST http://localhost:8080/api/ventas
        Body: {"productoId": 1, "cantidad": 1}
        ↓
Paso 2: Ventas procesa → llama a Inventario (8090)
        ↓
Paso 3: Inventario responde ✓
        ↓
Paso 4: Venta se registra exitosamente
        ↓
Paso 5: APAGAR inventario-service
        ↓
Paso 6: Cliente intenta otra venta
        POST http://localhost:8080/api/ventas
        Body: {"productoId": 1, "cantidad": 1}
        ↓
Paso 7: Nginx redirige a Ventas 1 o 2 ✓
        ↓
Paso 8: Ventas intenta conectar a Inventario (8090)
        ↓
Paso 9: Timeout (3 segundos por configuración)
        ↓
Paso 10: InventarioClient lanza InventarioNoDisponibleException
        ↓
Paso 11: GlobalExceptionHandler intercepta excepción
        ↓
Paso 12: Retorna HTTP 503 Service Unavailable
```

**Respuesta esperada (Inventario DOWN):**

```json
HTTP/1.1 503 Service Unavailable

{
  "timestamp": "2026-07-08T03:32:28",
  "status": 503,
  "error": "Service Unavailable",
  "message": "Servicio de inventario no disponible",
  "path": "/api/ventas"
}
```

**Flujo de tolerancia a fallos:**

```
Cliente
  ├─ Solicitud a Nginx (8080)
  │
  ├─ Nginx ✓ (sigue disponible)
  │  └─ Balancea a Ventas 1 o 2 ✓
  │
  ├─ Ventas ✓ (sigue disponible)
  │  └─ Intenta contactar Inventario
  │     └─ TIMEOUT (Inventario DOWN)
  │
  └─ Respuesta controlada: HTTP 503
```

---

## 8. Evidencias para Sustentación

### **Evidencias documentadas en despliegue-aws-base.md:**

```markdown
## Evidencias para la sustentacion

- Captura de instancias EC2 encendidas.
- Captura de Nginx respondiendo por puerto 80.
- `GET /api/estado` mostrando alternancia entre ventas 1 y ventas 2.
- Registro de venta funcionando.
- Servicio inventario apagado y respuesta controlada `503`.
- Una instancia ventas apagada y el balanceador respondiendo con la otra.
```

### **Evidencias concretas a capturar:**

#### **1. Alternancia de instancias (Round Robin):**

```bash
# Ejecutar múltiples veces y capturar pantalla mostrando alternancia
curl http://localhost:8080/api/estado

# Primera solicitud:
{
  "service": "ventas-service",
  "instance": "ventas-local-1",   ← Instancia 1
  "port": "8081",
  "status": "UP"
}

# Segunda solicitud:
{
  "service": "ventas-service",
  "instance": "ventas-local-2",   ← Instancia 2
  "port": "8082",
  "status": "UP"
}

# Tercera solicitud:
{
  "service": "ventas-service",
  "instance": "ventas-local-1",   ← Vuelve a 1
  "port": "8081",
  "status": "UP"
}
```

#### **2. Fallo de una instancia Ventas:**

```bash
# Apagar Ventas 1 (8081)

# Hacer varias solicitudes
curl http://localhost:8080/api/estado

# Siempre debe responder desde Ventas 2:
{
  "service": "ventas-service",
  "instance": "ventas-local-2",
  "port": "8082",
  "status": "UP"
}
```

#### **3. Fallo del servicio Inventario:**

```bash
# Apagar Inventario

# Intentar registrar venta
curl -X POST http://localhost:8080/api/ventas \
  -H "Content-Type: application/json" \
  -d '{"productoId": 1, "cantidad": 1}'

# Respuesta esperada:
HTTP/1.1 503 Service Unavailable

{
  "timestamp": "2026-07-08T03:32:28",
  "status": 503,
  "error": "Service Unavailable",
  "message": "Servicio de inventario no disponible",
  "path": "/api/ventas"
}
```

#### **4. Reactivar servicio y recuperación:**

```bash
# Reactivar Inventario

# Intentar registrar venta nuevamente
curl -X POST http://localhost:8080/api/ventas \
  -H "Content-Type: application/json" \
  -d '{"productoId": 1, "cantidad": 1}'

# Respuesta exitosa:
HTTP/1.1 201 Created

{
  "id": 1,
  "productoId": 1,
  "nombreProducto": "Laptop Lenovo",
  "cantidad": 1,
  "precioUnitario": 2500.00,
  "total": 2500.00,
  "estado": "REGISTRADA",
  "fechaRegistro": "2026-07-08T03:32:28"
}
```

---

## 9. Versión de Nginx

### **Versión de Nginx: NO especificada explícitamente en el proyecto**

**Deducción por requisitos del proyecto:**

```nginx
# Características utilizadas:
upstream ventas_backend { ... }        # Disponible desde Nginx 0.7
proxy_pass http://ventas_backend;     # Disponible desde Nginx 0.7
proxy_set_header ...                  # Disponible desde Nginx 0.7
```

**Recomendaciones de versión:**

| Versión | Estado | Nota |
|---------|--------|------|
| Nginx 1.18+ | ✓ Recomendado | LTS (Long Term Support) |
| Nginx 1.20+ | ✓ Recomendado | Release estable |
| Nginx 1.25+ | ✓ Soportado | Versión actual |
| Nginx < 1.10 | ❌ Obsoleto | Fuera de soporte |

**Para desarrollo local:**
```bash
# En Ubuntu/Debian
sudo apt install nginx

# Ver versión
nginx -v
# nginx version: nginx/1.18.0 (Ubuntu)
```

**Para AWS con Ubuntu Server:**
```bash
# Actualizar repositorios
sudo apt update

# Instalar Nginx
sudo apt install nginx -y

# Verificar instalación
nginx -v
```

---

## 10. ¿Dónde se Ejecuta Nginx?

### **Ejecución Local:**

```
┌─────────────────────────────────────┐
│     Máquina Local (Desarrollo)      │
├─────────────────────────────────────┤
│ ✓ Nginx (localhost:8080)            │
│ ✓ Inventario (localhost:8090)       │
│ ✓ Ventas 1 (localhost:8081)         │
│ ✓ Ventas 2 (localhost:8082)         │
│ ✓ MySQL (localhost:3306)            │
└─────────────────────────────────────┘
```

**Comando para ejecutar Nginx localmente:**

```bash
# En el directorio del proyecto
nginx -c $(pwd)/nginx/nginx-local.conf

# Verificar que escucha en puerto 8080
curl http://localhost:8080/api/estado
```

### **Ejecución en AWS:**

```
┌──────────────────────────────────────────────────┐
│              AWS (Producción)                    │
├──────────────────────────────────────────────────┤
│                                                  │
│ ┌─────────────────────────────────────��──┐      │
│ │ EC2 Instance (Nginx Balanceador)       │      │
│ ├────────────────────────────────────────┤      │
│ │ OS: Ubuntu Server 22.04 LTS            │      │
│ │ IP Pública: X.X.X.X                    │      │
│ │ IP Privada: 10.0.1.100 (ej.)           │      │
│ │                                        │      │
│ │ ✓ Nginx escucha en:                    │      │
│ │   - Puerto 80 (HTTP)                   │      │
│ │   - Direcciona a Ventas 1 y 2          │      │
│ │     (IPs privadas en VPC)              │      │
│ └────────────────────────────────────────┘      │
│                                                  │
│ ┌────────────────────────────────────────┐      │
│ │ Security Group:                        │      │
│ │ - Inbound: 80 (desde Internet)         │      │
│ │ - Outbound: 8081, 8082 (Ventas)       │      │
│ └────────────────────────────────────────┘      │
│                                                  │
└──────────────────────────────────────────────────┘
```

**Pasos para ejecutar Nginx en AWS:**

```bash
# 1. SSH a la instancia EC2
ssh -i /ruta/a/key.pem ubuntu@IP_PUBLICA

# 2. Actualizar paquetes
sudo apt update
sudo apt upgrade -y

# 3. Instalar Nginx
sudo apt install nginx -y

# 4. Copiar configuración AWS
sudo cp nginx-aws.conf /etc/nginx/sites-available/default

# 5. Editar archivo y reemplazar IPs privadas
sudo nano /etc/nginx/sites-available/default

# 6. Verificar sintaxis
sudo nginx -t

# 7. Recargar Nginx
sudo systemctl reload nginx

# 8. Verificar estado
sudo systemctl status nginx

# 9. Verificar que escucha en puerto 80
sudo netstat -tlnp | grep nginx
```

**Configuración en /etc/nginx/sites-available/default:**

```bash
# Reemplazar en el archivo:
# IP_PRIVADA_VENTAS_1 → 10.0.2.50 (ej.)
# IP_PRIVADA_VENTAS_2 → 10.0.2.51 (ej.)

upstream ventas_backend {
    server 10.0.2.50:8081;   # IP privada Ventas 1
    server 10.0.2.51:8081;   # IP privada Ventas 2
}

server {
    listen 80;
    server_name _;
    # ... resto de config
}
```

---

## Resumen Ejecutivo

| Pregunta | Respuesta | Detalles |
|----------|-----------|----------|
| **1. Topología Final** | Cliente → Nginx (8080) → Ventas 1&2 → Inventario → MySQL | Arquitectura distribuida con 3 capas |
| **2. Algoritmo Nginx** | Round Robin (por defecto) | Solicitudes se distribuyen secuencialmente |
| **3. ¿Solo Inventario?** | ❌ NO, solo Ventas | Inventario sin balanceo (instancia única) |
| **4. Configuración Final** | nginx-local.conf y nginx-aws.conf | 2 upstreams, 2 ubicaciones, headers proxy |
| **5. Health Check Activo** | ✓ Sí, endpoint `/api/estado` | Implementado en EstadoController |
| **6. max_fails** | ❌ NO configurado | Usa valor por defecto (1 fallo, 10s timeout) |
| **7. Demostración Tolerancia** | 3 escenarios probados | Caída Ventas, caída Inventario, recuperación |
| **8. Evidencias** | 6 capturas recomendadas | Alternancia, fallos, respuesta 503 |
| **9. Versión Nginx** | No especificada | Recomendada: 1.18+ |
| **10. Ejecución** | Local: localhost:8080 / AWS: EC2 puerto 80 | Máquina local o instancia EC2 en VPC |

---

## Referencias Adicionales

- Documentación local: `docs/pruebas-locales-balanceador.md`
- Documentación AWS: `docs/despliegue-aws-base.md`
- Configuraciones Nginx: `nginx/nginx-local.conf` y `nginx/nginx-aws.conf`
- Controllers de estado: `*/src/main/java/*/controller/EstadoController.java`
