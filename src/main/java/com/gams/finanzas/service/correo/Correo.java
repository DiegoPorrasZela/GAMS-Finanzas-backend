package com.gams.finanzas.service.correo;

/** Un correo listo para enviar: en HTML y en texto simple (para los lectores de correo que no muestran HTML). */
public record Correo(String para, String nombre, String asunto, String html, String texto) {
}
