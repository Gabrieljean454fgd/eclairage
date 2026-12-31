import XCTest

/// Parcours rejouables (équivalent des parcours Maestro d'Android) : l'appli est lancée avec `-uitest`
/// (pas de synchro ni de position réelle, plan PDF synthétique), chaque étape prend une capture d'écran.
/// Les captures sont jointes au résultat du test (.xcresult) et écrites dans /tmp/lumi_shots/<parcours>/ pour la CI.
class LumiUITestCase: XCTestCase {
    var app: XCUIApplication!
    private var step = 0

    override func setUp() {
        super.setUp()
        continueAfterFailure = true
        app = XCUIApplication()
        app.launchArguments = ["-uitest"]
        app.launch()
    }

    /// Capture d'écran numérotée dans l'ordre du parcours.
    func shot(_ name: String) {
        step += 1
        let label = String(format: "%02d_%@", step, name)
        let s = XCUIScreen.main.screenshot()
        let att = XCTAttachment(screenshot: s)
        att.name = label
        att.lifetime = .keepAlways
        add(att)
        let dir = "/tmp/lumi_shots/\(String(describing: Swift.type(of: self)))_\(self.name.split(separator: " ").last.map { String($0.dropLast()) } ?? "test")"
        try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
        try? s.pngRepresentation.write(to: URL(fileURLWithPath: "\(dir)/\(label).png"))
    }

    /// Élément cherché par identifiant, puis par libellé (bouton, texte, champ).
    func find(_ id: String, timeout: TimeInterval = 8) -> XCUIElement {
        let candidates: [XCUIElement] = [
            app.buttons[id].firstMatch, app.otherElements[id].firstMatch, app.textFields[id].firstMatch, app.textViews[id].firstMatch,
            app.staticTexts[id].firstMatch, app.switches[id].firstMatch, app.segmentedControls.buttons[id].firstMatch,
            app.tabBars.buttons[id].firstMatch, app.cells.containing(.staticText, identifier: id).firstMatch,
        ]
        let deadline = Date().addingTimeInterval(timeout)
        repeat {
            if let hit = candidates.first(where: { $0.exists }) { return hit }
            Thread.sleep(forTimeInterval: 0.3)
        } while Date() < deadline
        return candidates[0]
    }

    @discardableResult
    func tap(_ id: String, timeout: TimeInterval = 8) -> Bool {
        let e = find(id, timeout: timeout)
        guard e.exists else { XCTFail("Introuvable : \(id)"); return false }
        e.tap()
        return true
    }

    func saisir(_ id: String, _ text: String) {
        let e = find(id)
        guard e.exists else { XCTFail("Champ introuvable : \(id)"); return }
        e.tap()
        e.typeText(text)
    }

    func exists(_ id: String, timeout: TimeInterval = 3) -> Bool { find(id, timeout: timeout).exists }

    /// Remplace le contenu d'un champ (efface d'abord ce qu'il contient).
    func remplacer(_ id: String, _ text: String) {
        let e = find(id)
        guard e.exists else { XCTFail("Champ introuvable : \(id)"); return }
        e.tap()
        e.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 12) + text)
    }

    func pause(_ s: TimeInterval = 1) { Thread.sleep(forTimeInterval: s) }
}

extension LumiUITestCase {
    func dismissKeyboard() {
        guard app.keyboards.count > 0 else { return }
        let barre = app.toolbars.buttons["Terminé"].firstMatch
        if barre.exists { barre.tap(); pause(0.5); return }
        for k in ["Return", "return", "Done", "done", "Terminé", "Search", "Rechercher"] {
            let b = app.keyboards.buttons[k]
            if b.exists { b.tap(); pause(0.5); return }
        }
        app.swipeDown(); pause(0.5)
    }

    /// Bouton dont le libellé contient le texte (sans tenir compte de la casse).
    @discardableResult
    func tapContaining(_ text: String, timeout: TimeInterval = 8) -> Bool {
        let b = app.buttons.matching(NSPredicate(format: "label CONTAINS[c] %@", text)).firstMatch
        guard b.waitForExistence(timeout: timeout) else { XCTFail("Bouton introuvable : \(text)"); return false }
        b.tap(); return true
    }

    /// Ferme la feuille de partage (processus distinct : ses boutons ne sont pas toujours visibles de XCUITest).
    func dismissSheet() {
        let large = app.windows.firstMatch.frame.width >= 700
        for label in ["Close", "Fermer"] {
            let b = app.buttons[label].firstMatch
            if b.exists { b.tap(); pause(1); return }
        }
        if large {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.93, dy: 0.55)).tap()
        } else {
            // iPhone : feuille plein écran, bouton de fermeture en haut à droite.
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.90, dy: 0.118)).tap()
        }
        pause(1)
    }

    func planPoint(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate {
        find("plan_vue").coordinate(withNormalizedOffset: CGVector(dx: x, dy: y))
    }
}

/// Parcours du relevé Apple 0.5.0 : mêmes étapes que les parcours Maestro d'Android (accueil, thèmes, site, carte, plan, pose, export).
final class ParcoursTests: LumiUITestCase {
    /// Attend qu'un texte (identifiant) satisfasse la condition ; rend le dernier texte lu.
    @discardableResult
    func attendreTexte(_ id: String, timeout: TimeInterval, _ ok: (String) -> Bool) -> String {
        let deadline = Date().addingTimeInterval(timeout)
        var t = ""
        repeat {
            t = find(id, timeout: 2).label
            if ok(t) { return t }
            Thread.sleep(forTimeInterval: 1)
        } while Date() < deadline
        return t
    }

    /// Esclave de synchro avec un maître scripté (sans réseau ni micro) : ping/pong, visite liée, capture, top de synchro
    /// (chirps synthétiques détectés par le code de production), envoi du WAV annoncé, fin de visite, archive du journal.
    func testSynchroEsclaveSimule() {
        pause(2)
        tap("accueil_synchro"); pause(1)
        shot("synchro_avant_maitre")
        tap("synchro_simuler_maitre")
        let top = attendreTexte("synchro_dernier_top", timeout: 150) { $0.hasPrefix("Dernier top") }
        shot("synchro_top_recu")
        XCTAssertTrue(top.contains("2 chirp(s) entendu(s)"), "top de synchro : \(top)")
        XCTAssertTrue(top.contains("BEEF#3"), "chirp du maître identifié : \(top)")
        let media = attendreTexte("synchro_media", timeout: 60) { $0.hasPrefix("Média envoyé") }
        XCTAssertTrue(media.hasPrefix("Média envoyé"), "média : \(media)")
        let envoyes = attendreTexte("synchro_messages_envoyes", timeout: 60) { $0.contains("visit_ended") }
        shot("synchro_media_et_fin_de_visite")
        for t in ["hello", "pong", "status", "sensors", "sync_result", "media", "visit_ended"] {
            XCTAssertTrue(envoyes.contains(t), "message « \(t) » absent : \(envoyes)")
        }
        XCTAssertTrue(find("synchro_archive").label.hasPrefix("Archive ouverte"), "archive : \(find("synchro_archive").label)")
    }


    /// Maître de synchro (« Saisie ») avec un esclave simulé (sans réseau ni micro) : connexion, alignement des horloges, capture,
    /// top de synchro (chirps synthétiques détectés par le code de production, décalage connu de 2,5 ms), média reçu et rangé.
    func testSynchroMaitreSimule() {
        pause(2)
        tap("accueil_synchro"); pause(1)
        shot("synchro_choix_du_role")
        XCTAssertTrue(find("synchro_mode_maitre").exists, "bouton « Saisie (maître) » absent")
        XCTAssertTrue(find("synchro_mode_esclave").exists, "bouton « Captation-synchro (esclave) » absent")
        tap("synchro_mode_maitre")
        let bandeau = attendreTexte("synchro_bandeau_connexion", timeout: 40) { $0.hasSuffix("· synchronisé") }
        shot("maitre_esclave_connecte_et_aligne")
        XCTAssertEqual(bandeau, "Connecté : Esclave simulé (CI) · synchronisé")
        XCTAssertEqual(find("synchro_mode_actif").label, "Mode : Saisie (maître)")
        XCTAssertTrue(find("synchro_resume").label.hasPrefix("1/1 synchronisé(s)"), "résumé : \(find("synchro_resume").label)")
        XCTAssertEqual(find("synchro_etat_global").label, "synchronisé")
        XCTAssertEqual(find("synchro_esclave_1_connexion").label, "Connexion : connecté")
        XCTAssertTrue(find("synchro_esclave_1_alignement").label.hasPrefix("Alignement temporel : aligné à ±"), find("synchro_esclave_1_alignement").label)
        XCTAssertEqual(find("synchro_esclave_1_capture").label, "Capture : en capture")
        XCTAssertEqual(find("synchro_esclave_1_repere").label, "Repère spatial : repère non partagé (horodatage seul)")
        tap("synchro_top")
        // La ligne « Top » de l'esclave n'existe qu'une fois le résultat calculé : on l'attend sans la lire avant.
        var top = ""
        let fin = Date().addingTimeInterval(120)
        repeat {
            let e = app.staticTexts["synchro_esclave_1_top"].firstMatch
            if e.exists { top = e.label; if top.contains("décalage") { break } }
            pause(1)
        } while Date() < fin
        shot("maitre_top_resultat")
        XCTAssertTrue(top.contains("entendu, décalage 2,5 ms"), "top : \(top)")
        tap("synchro_arreter_captures")
        let media = attendreTexte("synchro_medias_recus", timeout: 60) { $0.hasPrefix("Média reçu de") }
        shot("maitre_media_recu")
        XCTAssertTrue(media.contains("SHA-256 vérifié"), "média : \(media)")
        XCTAssertTrue(find("synchro_esclave_1_capture").label.hasPrefix("Capture : arrêtée"), find("synchro_esclave_1_capture").label)
        let envoyes = find("synchro_messages_envoyes_maitre").label
        for t in ["hello", "ping", "start", "sync_round", "stop"] { XCTAssertTrue(envoyes.contains(t), "message « \(t) » absent : \(envoyes)") }
        XCTAssertTrue(find("synchro_archive_maitre").label.hasPrefix("Archive ouverte"), find("synchro_archive_maitre").label)
        tap("synchro_arreter"); pause(1)
        XCTAssertTrue(find("synchro_mode_maitre").exists, "retour au choix du rôle après l'arrêt")
        shot("maitre_arrete")
    }

    func testAccueilThemesReglagesSync() {
        pause(2)
        shot("accueil_jour")
        tap("theme_iconbutton"); pause(1); shot("accueil_nuit")
        tap("theme_iconbutton"); pause(1); shot("accueil_nuit_rouge")
        tap("theme_iconbutton"); pause(1)
        tap("accueil_reglages"); pause(1); shot("reglages")
        tap("reglages_retour")
        tap("accueil_synchro"); pause(1); shot("synchro_depuis_accueil")
        tap("synchro_retour"); pause(1)
        shot("accueil_retour")
    }

    func testSiteCartePlanPoseExport() {
        tap("accueil_nouveau_releve"); pause(1)
        shot("nouveau_site_vide")
        // Recherche d'adresse (réponse figée) : la carte s'ouvre à environ 20 m d'échelle, pas à 1100 km.
        XCTAssertTrue((find("nouveau_site_carte").value as? String ?? "").hasSuffix("km"), "vue d'ensemble au départ")
        saisir("nouveau_site_adresse_lieu", "1 rue exemple"); dismissKeyboard()
        tap("nouveau_site_rechercher"); pause(2)
        shot("site_adresse_resultats")
        tap("nouveau_site_resultat"); pause(4)
        shot("site_adresse_carte_20m")
        let largeur = find("nouveau_site_carte").value as? String ?? ""
        XCTAssertTrue(largeur.hasSuffix(" m") && !largeur.contains("km") && (Double(largeur.dropLast(2)) ?? 9999) <= 250, "largeur visible après recherche : \(largeur)")
        saisir("nouveau_site_latitude_wgs84", "43.6045")
        dismissKeyboard()
        saisir("nouveau_site_longitude", "1.444")
        dismissKeyboard()
        tap("nouveau_site_utiliser_ces_coordonnees"); pause(5)
        shot("site_origine_carte")
        let nom = find("nouveau_site_nom_du_site")
        if (nom.value as? String ?? "").contains("Nom du site") || (nom.value as? String ?? "").isEmpty { saisir("nouveau_site_nom_du_site", "Site de test"); dismissKeyboard() }
        shot("site_nom_ville")
        tap("nouveau_site_autour_de_l_origine"); pause(2)
        shot("site_rectangle_autour_origine")
        // Contours OSM récupérés tout seuls (réponse figée) : le bâtiment du rectangle est retenu ; un toucher le retire puis le remet.
        let retenus = app.staticTexts["nouveau_site_batiments_selectionnes"]
        XCTAssertTrue(retenus.waitForExistence(timeout: 20), "contours OSM : bâtiment retenu par le rectangle")
        shot("site_contours_osm")
        find("nouveau_site_carte").coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap(); pause(1)
        XCTAssertFalse(retenus.exists, "bâtiment retiré par un toucher")
        shot("site_batiment_retire")
        find("nouveau_site_carte").coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap(); pause(1)
        XCTAssertTrue(retenus.exists, "bâtiment remis par un toucher")
        tap("nouveau_site_tracer_le_rectangle"); pause(1)
        let carte = find("nouveau_site_carte")
        carte.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).press(forDuration: 0.2, thenDragTo: carte.coordinate(withNormalizedOffset: CGVector(dx: 0.6, dy: 0.55)))
        pause(1); shot("site_rectangle_deplace")
        tap("nouveau_site_tracer_le_rectangle")
        tap("nouveau_site_creer"); pause(10)
        shot("visite_fond_osm")
        tapContaining("Grille"); pause(2); shot("visite_fond_grille")
        tapContaining("OSM"); pause(6); shot("visite_fond_osm_retour")

        tap("session_synchro"); pause(1); shot("onglet_synchro")
        tap("session_calibrer"); pause(1); shot("onglet_calibrer_indisponible")
        tap("session_recaler"); pause(1); shot("onglet_recaler_indisponible")
        tap("session_releve"); pause(1)
        tap("plan_importer"); pause(3)
        shot("plan_importe_echelle_bloquee")
        planPoint(0.4, 0.6).tap(); pause(1)
        shot("pose_bloquee_message")
        tap("plan_regler_echelle"); pause(1)
        planPoint(0.34, 0.4).tap(); pause(0.5)
        planPoint(0.66, 0.4).tap(); pause(1)
        shot("echelle_deux_points")
        saisir("plan_distance", "10"); dismissKeyboard()
        tap("plan_echelle_valider"); pause(2)
        shot("plan_echelle_reglee")

        let recherche = app.textFields["Rechercher une famille ou un type"].firstMatch
        if recherche.waitForExistence(timeout: 5) { recherche.tap(); recherche.typeText("downlight"); dismissKeyboard() } else { XCTFail("Recherche du catalogue introuvable") }
        pause(1); shot("catalogue_recherche")
        tapContaining("downlight")
        planPoint(0.4, 0.4).tap(); pause(1)
        shot("point_touche")
        tapContaining("Enregistrer le relevé"); pause(1)
        shot("objet_pose_mini_menu")
        tap("carte_menu_dupliquer"); pause(1); shot("mini_menu_dupliquer_copie_a_deplacer")
        tap("carte_menu_annuler"); pause(1)
        shot("copie_posee_mini_menu")
        tap("carte_menu_supprimer"); pause(1); shot("mini_menu_supprimer_confirmer")
        tap("carte_menu_garder"); pause(1); shot("mini_menu_garder")
        tap("carte_menu_texte"); pause(1); shot("mini_menu_texte")
        saisir("carte_texte_commentaire", "à vérifier"); dismissKeyboard()
        tap("carte_texte_enregistrer"); pause(1)
        tap("carte_menu_supprimer"); pause(1)
        tap("carte_menu_supprimer_confirmer"); pause(1); shot("mini_menu_supprime")
        tapContaining("Annuler"); pause(1); shot("suppression_annulee")

        // Pose en série, de A à B (maquette du 31/12) : replié par défaut, deux appuis sur la carte, refus, pose, annulation groupée.
        XCTAssertFalse(exists("session_serie_point_a", timeout: 1), "section repliée par défaut")
        tap("session_serie_entete"); pause(1)
        shot("serie_ouverte_vide")
        planPoint(0.25, 0.75).tap(); pause(1)
        XCTAssertEqual(find("session_serie_point_a").label, "Point A posé")
        planPoint(0.75, 0.75).tap(); pause(1)
        XCTAssertEqual(find("session_serie_point_b").label, "Point B posé")
        remplacer("session_serie_nombre", "6"); dismissKeyboard(); pause(1)
        XCTAssertTrue(find("session_serie_apercu").label.contains("6 objets, de A à B"), "résumé chiffré : \(find("session_serie_apercu").label)")
        shot("serie_ab_6_objets")
        remplacer("session_serie_nombre", "1"); dismissKeyboard(); pause(1)
        XCTAssertEqual(find("session_serie_refus").label, "Nombre d'objets : de 2 à 200.")
        shot("serie_refus_nombre")
        remplacer("session_serie_nombre", "6"); dismissKeyboard()
        tap("session_serie_mode_ecart"); pause(1)
        remplacer("session_serie_ecart", "0,1"); dismissKeyboard(); pause(1)
        XCTAssertEqual(find("session_serie_refus").label, "Écart trop petit : 0,3 m minimum entre deux objets.")
        shot("serie_refus_ecart")
        remplacer("session_serie_ecart", "2"); dismissKeyboard(); pause(1)
        shot("serie_mode_ecart")
        tap("session_serie_mode_nombre"); pause(1)
        tap("session_serie_refaire_b"); pause(1)
        XCTAssertEqual(find("session_serie_point_b").label, "Puis le point B")
        planPoint(0.75, 0.75).tap(); pause(1)
        tap("session_serie_numeroter"); pause(1)
        shot("serie_numerotation")
        tap("session_serie_poser"); pause(2)
        shot("serie_posee")
        tap("session_message_annuler"); pause(1)
        shot("serie_annuler_confirmation")
        app.alerts.buttons["Garder"].tap(); pause(1)
        shot("serie_gardee")
        tap("session_message_annuler"); pause(1)
        app.alerts.buttons["Retirer les 6"].tap(); pause(1)
        shot("serie_retiree")
        tap("session_message_refaire"); pause(1)
        shot("serie_refaite")

        tap("session_annoter"); pause(1); shot("onglet_annoter")
        tap("session_replier"); pause(1); shot("panneau_replie")
        tap("session_replier"); pause(1)
        tap("session_plein"); pause(1); shot("carte_pleine")
        tap("session_plein"); pause(1)
        tap("session_annoter_note"); pause(1)
        planPoint(0.7, 0.25).tap(); pause(1); shot("annoter_note_posee")
        tap("session_annoter_ligne"); pause(1)
        planPoint(0.2, 0.3).tap(); planPoint(0.4, 0.2).tap(); planPoint(0.5, 0.35).tap(); pause(1)
        tap("session_annoter_fin"); pause(1); shot("annoter_ligne")
        tap("session_annoter_formes"); pause(1)
        planPoint(0.55, 0.5).tap(); planPoint(0.85, 0.8).tap(); pause(1); shot("annoter_rectangle")
        tap("session_annoter_selection"); pause(1)
        planPoint(0.7, 0.5).tap(); pause(1); shot("menu_forme")
        tap("carte_menu_dupliquer"); pause(1); shot("forme_dupliquee")
        tap("carte_menu_deplacer"); pause(1)
        planPoint(0.3, 0.9).press(forDuration: 0.1, thenDragTo: planPoint(0.4, 0.93)); pause(1); shot("forme_deplacement")
        tap("carte_menu_valider"); pause(1); shot("forme_deplacee")
        tap("carte_menu_texte"); pause(1)
        saisir("carte_texte_libelle", "local technique"); dismissKeyboard()
        tap("carte_texte_enregistrer"); pause(1); shot("forme_texte")
        planPoint(0.25, 0.75).press(forDuration: 0.9); pause(1); shot("appui_long_ajouter_ici")
        tap("carte_menu_ajout_0"); pause(1); shot("appui_long_note_posee")
        tap("theme_iconbutton"); pause(1); shot("visite_nuit")
        tap("theme_iconbutton"); pause(1); shot("visite_nuit_rouge")
        tap("theme_iconbutton"); pause(1)
        tap("session_export"); pause(1); shot("onglet_export")
        tap("export_visite"); pause(4); shot("export_feuille_de_partage")
        dismissSheet(); shot("export_apres_partage")
        tap("session_terminer_la_session"); pause(2)
        shot("accueil_avec_releve")
        tap("accueil_site_exporter"); pause(4); shot("accueil_export_feuille")
        dismissSheet()
        shot("accueil_export_fin")
    }
}
