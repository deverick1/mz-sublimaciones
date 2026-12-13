# language: es
Característica: Redirección automática al panel de administración tras login de administrador
  Como administrador de MZ Sublimaciones
  Quiero ser redirigido automáticamente al panel de administración (/admin) al iniciar sesión
  Para acceder de inmediato a la gestión sin navegar manualmente desde el menú de usuario

  Esquema del escenario: Administrador inicia sesión desde una vista pública y es redirigido a /admin
    Dado que el usuario se encuentra en la ruta "<rutaOrigen>"
    Y el servidor autentica exitosamente al usuario con rol "ADMIN" y "debeCambiarClave" en falso
    Cuando se completa el inicio de sesión y se persiste la sesión local
    Entonces la acción post-autenticación debe ser redirección hacia "/admin"
    Y el navegador debe navegar directamente a "/admin"

    Ejemplos:
      | rutaOrigen              |
      | /                       |
      | /catalogo-personalizado |
      | /carrito                |
      | /perfil                 |

  Escenario: Administrador que ya está en /admin no dispara una redirección redundante
    Dado que el usuario se encuentra en la ruta "/admin"
    Y el usuario autenticado posee rol "ADMIN"
    Cuando se evalúa el destino post-autenticación
    Entonces la acción debe ser permanecer en la página actual ("stay") sin redirigir

  Esquema del escenario: Normalización de rol ADMIN con espacios, minúsculas o prefijo ROLE_
    Dado que el usuario se encuentra en la ruta "/"
    Y la respuesta de autenticación informa el rol "<rolVariante>"
    Cuando se evalúa el destino post-autenticación
    Entonces la acción post-autenticación debe ser redirección hacia "/admin"

    Ejemplos:
      | rolVariante |
      | admin       |
      |  ADMIN      |
      | ROLE_ADMIN  |

  Esquema del escenario: Usuarios no administradores conservan el comportamiento actual de navegación
    Dado que el usuario se encuentra en la ruta "<rutaOrigen>"
    Y el usuario autenticado posee rol "<rol>"
    Cuando se evalúa el destino post-autenticación
    Entonces la acción debe ser "<accionEsperada>" y no redirigir a "/admin"

    Ejemplos:
      | rutaOrigen | rol      | accionEsperada |
      | /          | CLIENTE  | stay           |
      | /carrito   | CLIENTE  | stay           |
      | /perfil    | CLIENTE  | reload         |
      | /          | EMPLEADO | stay           |
      | /perfil    | EMPLEADO | reload         |

  Esquema del escenario: Entradas nulas, vacías o desconocidas en rol o ruta se manejan de forma segura sin excepciones
    Dado que el usuario se encuentra en la ruta "<rutaOrigen>"
    Y el rol recibido es "<rol>"
    Cuando se evalúa el destino post-autenticación
    Entonces no se lanza ninguna excepción
    Y la acción debe ser "<accionEsperada>"

    Ejemplos:
      | rutaOrigen | rol   | accionEsperada |
      |            |       | stay           |
      | /          | null  | stay           |
      | /perfil    | null  | reload         |
      | /          | GUEST | stay           |

  Escenario: Cambio obligatorio de clave temporal tiene prioridad sobre la redirección al panel
    Dado que el usuario se encuentra en la ruta "/"
    Y la respuesta de autenticación indica "debeCambiarClave" en verdadero
    Cuando se evalúa el destino post-autenticación
    Entonces la acción debe ser redirección hacia "/clave-temporal"

  Escenario: Inicio de sesión fallido de administrador no persiste sesión ni redirige
    Dado que el usuario intenta iniciar sesión con credenciales inválidas
    Cuando el endpoint POST /api/auth/login responde con 401 Unauthorized
    Entonces no se guarda la sesión ni se invoca redirección a "/admin"
