package de.apollon.domain.regelwerk;

/**
 * Eine Klasse, wie das Regelwerk sie ausschreibt.
 *
 * @param name   z. B. "Recurve Damen"
 * @param nummer Klassennummer auf Startkarte und Liste: DSB die SpO-Ziffer, sonst das Kürzel des Regelwerks
 *               (04_Offene_Fragen Nr. 24). null, wenn es keine gibt
 */
public record Wettkampfklasse(Klassenkennung kennung, String name, String nummer) {
}
