# Arquitectura

| Módulo | Contiene | Depende de |
|---|---|---|
| domain | Entidades, casos de uso, contratos de repositorio (Kotlin puro) | Nada |
| data | Room, repositorios, respaldo | domain |
| presentation | Compose, ViewModels | domain |
| app | Unión de las piezas | Todos |

- MVVM con flujo de datos en un sentido
- Kotlin, Jetpack Compose, Material 3 (estable), Room 3 con KSP
- Gráficos: Vico 3 (línea, barras, dona) con tema propio; ranking horizontal en Compose
- Versiones: se fija en la fase 0 un conjunto estable y compatible. Referencia al 23/12/2026: Compose 1.13.1, Material 3 1.5.0, Kotlin 2.5.0, AGP 9.5.0, Room 3.0, Vico 3.x (compatibilidad por verificar al compilar)
- minSdk 30, sin permiso de internet
- GitHub Actions, repositorio privado, firma fija del APK (guardada como secreto; sin ella no se puede actualizar sin perder datos)
- Pruebas automáticas del dominio
- Clave guardada como hash con sal. La base de datos no se cifra en esta fase.

- La clave se pide solo al abrir la app
