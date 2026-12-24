package fr.reveil.app

import fr.reveil.app.domain.AppVersion
import org.junit.Assert.*
import org.junit.Test

class AppVersionTest {
    @Test fun compares_numbers_not_text() {
        assertTrue(AppVersion.isNewer("v1.18.33", "1.17.32"))
        assertTrue(AppVersion.isNewer("1.10.1", "1.9.40"))
        assertTrue(AppVersion.isNewer("2.0", "1.99.99"))
        assertFalse(AppVersion.isNewer("1.18.33", "1.18.33"))
        assertFalse(AppVersion.isNewer("1.17.32", "1.18.33"))
    }

    @Test fun doubtful_values_never_announce_an_update() {
        for (s in listOf(null, "", "latest", "v1", "1.18-beta", "1.99999999999.0")) assertFalse(AppVersion.isNewer(s, "1.18.33"))
        assertNull(AppVersion.fromReleaseJson("{\"message\":\"API rate limit exceeded\"}"))
        assertNull(AppVersion.fromReleaseJson("<html>portail Wi-Fi</html>"))
    }

    @Test fun reads_the_github_answer() =
        assertEquals("1.17.32", AppVersion.fromReleaseJson("""{"id":1,"tag_name": "v1.17.32","name":"Horloge 1.17.32","body":"tag"}"""))
}
