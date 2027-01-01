package app.minilove.android.core.update

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Test

class InstallProblemTest {
    @Test
    fun tappingCancelIsNotAProblem() = assertEquals(
        null,
        installProblem(PackageInstaller.STATUS_FAILURE_ABORTED, "INSTALL_FAILED_ABORTED: User rejected permissions"),
    )

    @Test
    fun aPlayProtectRefusalIsExplained() {
        val text = "INSTALL_FAILED_VERIFICATION_FAILURE: Package Verification Result"
        assertEquals(UpdateProblem.BLOCKED, installProblem(PackageInstaller.STATUS_FAILURE_ABORTED, text))
        assertEquals(UpdateProblem.BLOCKED, installProblem(PackageInstaller.STATUS_FAILURE_BLOCKED, null))
    }

    @Test
    fun anythingElseIsAFailure() =
        assertEquals(UpdateProblem.FAILED, installProblem(PackageInstaller.STATUS_FAILURE_STORAGE, null))
}
