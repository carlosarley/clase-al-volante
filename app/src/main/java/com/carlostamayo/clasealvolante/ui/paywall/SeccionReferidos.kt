package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.repository.EstadoReferidos
import com.carlostamayo.clasealvolante.data.repository.ResultadoCodigo
import com.carlostamayo.clasealvolante.domain.cuenta.Referidos
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Invita y gana": tu código (sale de tu nombre), el botón para compartir la
 * app y, si tu cuenta es nueva, dónde escribir el código de quien te invitó.
 */
@Composable
internal fun SeccionReferidos(
    estado: EstadoReferidos,
    onCompartir: (String) -> Unit,
    onCopiar: (String) -> Unit,
    onReintentar: () -> Unit,
    usarCodigo: suspend (String) -> ResultadoCodigo,
    ahora: Long = System.currentTimeMillis()
) {
    TarjetaSeccion(
        titulo = "Tu código de invitación",
        descripcion = "Por cada instructor que instale la app con tu código e inicie " +
            "sesión, ganas ${Referidos.DIAS_POR_REFERIDO} días sin publicidad. Puedes " +
            "acumular hasta ${Referidos.TOPE_DIAS} días."
    ) {
        Spacer(Modifier.height(12.dp))
        val codigo = estado.codigo
        if (codigo == null) {
            TextoAyuda("Conéctate a internet para ver tu código.")
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onReintentar, modifier = Modifier.fillMaxWidth()) {
                Text("Reintentar")
            }
            return@TarjetaSeccion
        }
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Text(
                    codigo,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onCopiar(codigo) }) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Copiar código",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onCompartir(codigo) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Compartir la app")
        }
        Spacer(Modifier.height(12.dp))
        Text(resumenAmigos(estado.amigos), fontWeight = FontWeight.SemiBold)
        if (estado.sinPublicidadHasta > ahora) {
            TextoAyuda("Sin publicidad hasta el ${fecha(estado.sinPublicidadHasta)}.")
        }
        if (Referidos.enElTope(estado.sinPublicidadHasta, ahora)) {
            TextoAyuda(
                "Llegaste al tope de ${Referidos.TOPE_DIAS} días. Cuando baje tu saldo, " +
                    "los nuevos invitados vuelven a sumar."
            )
        }
    }

    when {
        estado.invitadoCon != null -> TarjetaSeccion(
            titulo = "Te invitó alguien",
            descripcion = "Entraste con el código ${estado.invitadoCon}."
        ) {}
        estado.puedeUsarCodigo -> UsarCodigo(usarCodigo)
    }
}

@Composable
private fun UsarCodigo(usarCodigo: suspend (String) -> ResultadoCodigo) {
    val scope = rememberCoroutineScope()
    var texto by remember { mutableStateOf("") }
    var enviando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    TarjetaSeccion(
        titulo = "¿Te invitó otro instructor?",
        descripcion = "Escribe su código y quien te invitó gana ${Referidos.DIAS_POR_REFERIDO} días sin publicidad."
    ) {
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it.take(16); aviso = null },
                label = { Text("Código") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth()
            )
            aviso?.let { TextoAyuda(it) }
            OutlinedButton(
                onClick = {
                    enviando = true
                    scope.launch {
                        aviso = mensaje(usarCodigo(texto))
                        enviando = false
                    }
                },
                enabled = texto.isNotBlank() && !enviando,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (enviando) "Revisando…" else "Usar código") }
        }
    }
}

private fun resumenAmigos(amigos: Int) = when (amigos) {
    0 -> "Aún nadie ha entrado con tu código."
    1 -> "1 instructor entró con tu código."
    else -> "$amigos instructores entraron con tu código."
}

private fun mensaje(resultado: ResultadoCodigo) = when (resultado) {
    ResultadoCodigo.LISTO -> "¡Listo! Gracias por decirnos quién te invitó."
    ResultadoCodigo.NO_EXISTE -> "Ese código no existe. Revisa que esté bien escrito."
    ResultadoCodigo.PROPIO -> "Ese es tu propio código: compártelo con otros instructores."
    ResultadoCodigo.YA_USASTE -> "Ya habías usado un código antes."
    ResultadoCodigo.FUERA_DE_PLAZO ->
        "El código solo se puede usar en los primeros ${Referidos.DIAS_PARA_USAR_CODIGO} días."
    ResultadoCodigo.SIN_CONEXION -> "No se pudo revisar. Revisa tu internet e intenta de nuevo."
}

private fun fecha(millis: Long): String =
    SimpleDateFormat("d 'de' MMMM", Locale("es", "CO")).format(Date(millis))
