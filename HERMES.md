# Hermes Agent en Control por voz

Control por voz puede conectarse con Hermes Agent ejecutándose en Termux. En el mismo dispositivo, Hermes debe tener habilitada su API compatible con OpenAI y escuchar en `127.0.0.1:8642`. La conexión es opcional y se configura en Configuración.

En `~/.hermes/.env` de Termux configurá:

```
API_SERVER_ENABLED=true
API_SERVER_KEY=una-clave-larga-y-secreta
API_SERVER_PORT=8642
```

Iniciá el gateway de Hermes en Termux y comprobá la respuesta desde Termux:

```
curl http://127.0.0.1:8642/v1/chat/completions \
  -H "Authorization: Bearer CLAVE" \
  -H "Content-Type: application/json" \
  -d '{"model":"hermes-agent","messages":[{"role":"user","content":"Respondé hola"}]}'
```

En Control por voz → Configuración → Conectar con Hermes, usá `http://127.0.0.1:8642/v1`, ingresá la clave y tocá **Probar**. Activá la integración para que las órdenes no reconocidas se consulten a Hermes. Decir «Hermes, …» hace una consulta directa.

Por defecto no se envían etiquetas de pantalla. La opción «Compartir etiquetas visibles» debe activarse para que Hermes pueda referirse a los controles accesibles. Se omiten campos editables y contraseñas. Tocar controles requiere aprobación en pantalla. Las llamadas, escritura y otras acciones no incluidas en la lista de prueba no se ejecutan desde una respuesta de Hermes.

La APK solo permite HTTP hacia `localhost` y `127.0.0.1`. Para otro host se requiere HTTPS. Las órdenes para mostrar u ocultar etiquetas se procesan localmente. Durante las respuestas habladas, la escucha se pausa y se reanuda al finalizar para evitar que Hermes se escuche a sí mismo.
