# Guía de Publicación y Porteo de YumeChat a PC con Yumechat.xyz 🚀

¡Felicidades por comprar tu dominio **Yumechat.xyz**! Has creado un proyecto increíble con Yume2 / YumeChat, y ahora tienes una versión web de escritorio optimizada para PC lista para desplegarse en tu propio dominio.

Esta guía paso a paso te explica cómo compilar y publicar tu aplicación web en **Yumechat.xyz** utilizando servicios gratuitos y rápidos como **Firebase Hosting**, **Vercel** o **Netlify**.

---

## 📂 Archivos Creados para la Versión Web (PC)
En la carpeta `/web` de tu proyecto encontrarás la aplicación web moderna construida con **React, Vite y Tailwind CSS**, que incluye:
- **Chats con IA en tiempo real** (conectado directamente a la API de Gemini con tu propia clave).
- **Gestión de Personajes IA** (crea y personaliza nuevos personajes).
- **Foro (YumeFeed)** y **Diarios Canvas**.
- **Diseño responsive adaptado para pantallas de PC y dispositivos móviles**.

---

## 🛠️ Opción 1: Desplegar en Firebase Hosting (Recomendado)
Dado que el proyecto utiliza Firebase, puedes alojar tu web directamente allí de forma gratuita y súper rápida:

1. Instala Firebase CLI en tu terminal (si no lo tienes):
   ```bash
   npm install -g firebase-tools
   ```
2. Inicia sesión en tu cuenta de Google:
   ```bash
   firebase login
   ```
3. En la carpeta `/web`, instala las dependencias y compila el proyecto:
   ```bash
   cd web
   npm install
   npm run build
   ```
4. Inicializa Firebase Hosting en la carpeta web:
   ```bash
   firebase init hosting
   ```
   * Selecciona tu proyecto de Firebase existente.
   * Como directorio público (`public directory`), escribe: `dist`
   * ¿Configurar como aplicación de una sola página (SPA)? Responde: `Sí` (`y`).
5. Despliega tu app:
   ```bash
   firebase deploy
   ```
6. **Conectar Yumechat.xyz en Firebase Console**:
   * Entra a [Firebase Console](https://console.firebase.google.com/) -> Hosting.
   * Haz clic en **"Agregar dominio personalizado"** (`Add custom domain`).
   * Escribe `Yumechat.xyz` y sigue las instrucciones para añadir los registros DNS (TXT y A) que te proporcione Firebase en tu proveedor de dominio.

---

## 🚀 Opción 2: Desplegar en Vercel o Netlify (Súper Fácil y Automático)
Si prefieres un despliegue inmediato con conexión automática a GitHub:

1. Sube tu repositorio a GitHub.
2. Entra a [Vercel](https://vercel.com/) o [Netlify](https://netlify.com/) e inicia sesión con tu cuenta de GitHub.
3. Haz clic en **"Import Project"** y selecciona tu repositorio de YumeChat.
4. Configura los ajustes de compilación:
   * **Root Directory:** `web`
   * **Build Command:** `npm run build`
   * **Output Directory:** `dist`
5. Haz clic en **Deploy**.
6. En la sección de configuración de dominio de Vercel/Netlify, añade `Yumechat.xyz` y configura los DNS en tu registrador de dominios (añadiendo los registros CNAME o A que te indiquen).

---

¡Disfruta de tu dominio **Yumechat.xyz** y de tu increíble comunidad disfrutando de YumeChat en PC! ✨
