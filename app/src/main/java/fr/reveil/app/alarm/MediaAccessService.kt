package fr.reveil.app.alarm

import android.service.notification.NotificationListenerService

/**
 * Service vide : son activation par l'utilisateur (Paramètres > Accès aux notifications) est la condition officielle
 * pour qu'Android autorise le réveil à envoyer « Lecture » à la session média de YouTube Music.
 * Aucune notification n'est lue ni enregistrée.
 */
class MediaAccessService : NotificationListenerService()
