package com.carlostamayo.clasealvolante.ui.avisos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.domain.avisos.EnlacesGrupos
import com.carlostamayo.clasealvolante.domain.avisos.GruposAlumnos
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import kotlinx.coroutines.flow.Flow

/**
 * Invitación de una sola vez a los alumnos que ya estaban antes de crear los
 * grupos: a cada uno le llegan los de sus vehículos y el general. Los nuevos
 * no hace falta invitarlos aquí: los enlaces van solos en su link de agenda.
 */
@Composable
fun InvitarGruposScreen(
    alumnosActivos: Flow<List<AlumnoEntity>>,
    prefsContacto: PreferenciasContacto,
    enlaces: EnlacesGrupos,
    onVolver: () -> Unit
) {
    val alumnosCargados by alumnosActivos.collectAsState(initial = null)
    val contacto = rememberContactoLauncher(prefsContacto)
    val envio = rememberEnvioUnoAUno()

    val destinatarios = alumnosCargados?.filter {
        it.telefono.isNotBlank() && GruposAlumnos.invitacion(it, enlaces).isNotEmpty()
    }
    val pendientes = envio.pendientes(destinatarios.orEmpty())

    fun enviar(alumno: AlumnoEntity) {
        envio.abriendo(alumno.id)
        contacto.whatsApp(alumno.telefono, GruposAlumnos.invitacion(alumno, enlaces))
    }

    ContactoDialogs(contacto)
    PantallaConCabecera(
        titulo = "Invitar a los grupos",
        tema = TemaCabecera.AVISOS,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
            }
        }
    ) { padding ->
        when {
            destinatarios == null ->
                ListaCargando(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp))
            !enlaces.hayAlguno -> Text(
                "Todavía no tienes grupos.\n\nPega sus enlaces en Cuenta → Mensajes → " +
                    "Grupos de WhatsApp y vuelve aquí.",
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                if (pendientes.isEmpty()) "Ya los invitaste a todos ✅"
                                else "Faltan ${pendientes.size} de ${destinatarios.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Se hace una sola vez. A cada uno le llegan los grupos de su " +
                                    "vehículo y el general; los alumnos nuevos los reciben solos " +
                                    "con su link de agenda.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (pendientes.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { enviar(pendientes.first()) }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                                    Text("  Invitar a " + pendientes.first().nombre.trim().substringBefore(' '))
                                }
                            }
                        }
                    }
                }
                items(destinatarios, key = { it.id }) { alumno ->
                    DestinatarioCard(
                        alumno = alumno,
                        yaEnviado = alumno.id in envio.enviados,
                        habilitado = true,
                        onEnviar = { enviar(alumno) },
                        onDesmarcar = { envio.desmarcar(alumno.id) }
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
