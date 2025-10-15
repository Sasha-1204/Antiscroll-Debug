package com.example.antiscroll // ASSURE-TOI QUE CE PAQUET EST CORRECT !

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusTextView: TextView
    private lateinit var grantUsageButton: Button
    private lateinit var grantAccessibilityButton: Button
    private lateinit var grantOverlayButton: Button
    private val TAG = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CHARGEMENT DE TA MISE EN PAGE XML AVEC LES BOUTONS
        setContentView(R.layout.activity_main)

        // Initialisation des éléments de l'interface
        statusTextView = findViewById(R.id.usageTextView)
        grantUsageButton = findViewById(R.id.grantPermissionButton)
        grantAccessibilityButton = findViewById(R.id.grantAccessibilityButton)
        grantOverlayButton = findViewById(R.id.grantOverlayButton)

        // Gestion des clics sur les boutons pour demander les permissions
        grantUsageButton.setOnClickListener {
            requestUsageStatsPermission()
        }

        grantAccessibilityButton.setOnClickListener {
            requestAccessibilityPermission()
        }

        grantOverlayButton.setOnClickListener {
            requestOverlayPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        // Vérifie les permissions et démarre le service à chaque fois qu'on revient sur l'app
        checkPermissionsAndStartService()

        // Bloque l'accès aux boutons de désactivation dans l'application elle-même
        // (Vérifie si le service de blocage est actif)
        val isBlocked = BlockingAccessibilityService.shouldBlock
        grantUsageButton.isEnabled = !isBlocked
        grantAccessibilityButton.isEnabled = !isBlocked
        grantOverlayButton.isEnabled = !isBlocked

        if(isBlocked) {
            statusTextView.text = "Limite de 30 minutes atteinte. L'application est verrouillée pour la journée et le scroll sera bloqué."
        }
    }

    private fun checkPermissionsAndStartService() {
        val hasUsage = hasUsageStatsPermission(this)
        val isAccessibilityEnabled = isAccessibilityServiceEnabled(this)
        val hasOverlay = hasOverlayPermission()

        var statusMessage = "Statut de l'application :\n"
        var allGranted = true

        // --- Vérification et Affichage pour la Permission 1 : Statistiques d'Utilisation ---
        if (!hasUsage) {
            statusMessage += "❌ 1. Statistiques d'Utilisation Manquante.\n"
            grantUsageButton.visibility = Button.VISIBLE
            allGranted = false
        } else {
            statusMessage += "✅ 1. Statistiques d'Utilisation Accordées.\n"
            grantUsageButton.visibility = Button.GONE
        }

        // --- Vérification et Affichage pour la Permission 2 : Service d'Accessibilité ---
        if (!isAccessibilityEnabled) {
            statusMessage += "❌ 2. Service d'Accessibilité (Blocage) Désactivé.\n"
            grantAccessibilityButton.visibility = Button.VISIBLE
            allGranted = false
        } else {
            statusMessage += "✅ 2. Service d'Accessibilité (Blocage) Activé.\n"
            grantAccessibilityButton.visibility = Button.GONE
        }

        // --- Vérification et Affichage pour la Permission 3 : Overlay ---
        if (!hasOverlay) {
            statusMessage += "❌ 3. Permission Pop-up (Overlay) Manquante.\n"
            grantOverlayButton.visibility = Button.VISIBLE
            allGranted = false
        } else {
            statusMessage += "✅ 3. Permission Pop-up (Overlay) Accordée.\n"
            grantOverlayButton.visibility = Button.GONE
        }

        statusTextView.text = statusMessage

        // --- Démarrage du Service de Suivi ---
        if (allGranted) {
            if (!BlockingAccessibilityService.shouldBlock) {
                statusTextView.text = statusMessage + "\nService de suivi démarré. Le blocage du scroll s'activera après 30 min."
            }
            startService(Intent(this, UsageTrackerService::class.java))
        } else {
            // Arrête le service si une permission manque
            stopService(Intent(this, UsageTrackerService::class.java))
        }
    }

    // --- Fonctions de Vérification et Demande de Permissions ---

    private fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun requestUsageStatsPermission() {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    private fun isAccessibilityServiceEnabled(context: Context): Boolean {
        // Vérifie si notre service d'accessibilité est actif
        val expectedComponentName = context.packageName + "/" + BlockingAccessibilityService::class.java.simpleName
        val settingValue = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        return settingValue?.contains(expectedComponentName) == true
    }

    private fun requestAccessibilityPermission() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun hasOverlayPermission(): Boolean {
        // Vérifie la permission de dessiner sur d'autres applications
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }
}