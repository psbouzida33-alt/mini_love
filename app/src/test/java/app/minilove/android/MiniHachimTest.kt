package app.minilove.android

import android.graphics.Bitmap
import android.graphics.Canvas
import app.minilove.android.feature.pet.Pet
import app.minilove.android.feature.pet.PetActs
import app.minilove.android.feature.pet.PetGrab
import app.minilove.android.feature.pet.PetLines
import app.minilove.android.feature.pet.PetPainter
import app.minilove.android.feature.pet.PetWorld
import app.minilove.android.feature.pet.Release
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class MiniHachimTest {
    private fun world(seed: Int = 1) = PetWorld(400f, 800f, 0.85f, Random(seed))
    private fun pet(world: PetWorld, x: Float = 200f) = Pet('c', world).also {
        it.x = x
        it.y = world.floor
        it.state = "idle"
    }

    private fun Pet.run(seconds: Int, each: () -> Unit = {}) = repeat(seconds * 30) {
        step(1 / 30f)
        each()
    }

    /** One picture of every activity, to look at. */
    @Test
    fun everyActivityDraws() {
        val acts = PetActs.map { it.first }.filter { it != "visit" } + listOf("idle", "sit", "hold", "fall", "climb", "chat")
        val columns = 6
        val cell = 220 to 260
        val sheet = Bitmap.createBitmap(columns * cell.first, ((acts.size + columns - 1) / columns) * cell.second, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xFF20303F.toInt())
        val painter = PetPainter()
        acts.forEachIndexed { i, act ->
            val pet = Pet("abcd"[i % 4], PetWorld(220f, 240f, 1f, Random(i)))
            pet.y = 240f
            pet.x = 110f
            pet.state = act
            pet.t = 0.4f
            if (act == "hang" || act == "climb") pet.y = 200f
            if (act in PetLines) pet.talk(act)
            canvas.save()
            canvas.translate((i % columns) * cell.first + 110f, (i / columns) * cell.second + 240f)
            painter.draw(canvas, pet, null)
            canvas.restore()
        }
        File("src/test/screenshots/mini_hachim.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun aFreeCharacterWandersButNeverLeavesTheWorld() {
        for (seed in 0..20) {
            val world = world(seed)
            world.remember(100f, 400f)
            val pet = pet(world)
            val seen = mutableSetOf<String>()
            pet.run(600) {
                seen += pet.state
                assertTrue("x ${pet.x} in ${pet.state}", pet.x in -20f..world.width + 20)
                assertTrue("y ${pet.y} in ${pet.state}", pet.y in -50f..world.floor + 1)
            }
            assertTrue("It should keep finding things to do, did $seen", seen.size > 5)
        }
    }

    @Test
    fun putSomewhereItStaysThereWhateverItDoes() {
        val pet = pet(world())
        val grab = PetGrab(pet)
        grab.down(pet.x, pet.y - 40, 0)
        grab.move(120f, 300f, 200)
        grab.move(120f, 300f, 600)
        assertEquals(Release.PLACED, grab.up(900))
        val where = pet.x to pet.y
        val seen = mutableSetOf<String>()
        pet.run(600) {
            seen += pet.state
            assertEquals(where, pet.x to pet.y)
        }
        assertTrue("It still does things, did $seen", seen.size > 5)
        pet.perform("tea")
        assertEquals("tea", pet.state)
        assertEquals(where, pet.x to pet.y)
    }

    @Test
    fun flickedItFallsAndIsFreeAgain() {
        val world = world()
        val pet = pet(world)
        pet.anchored = true
        val grab = PetGrab(pet)
        grab.down(200f, 760f, 0)
        grab.move(200f, 500f, 16)
        grab.move(260f, 300f, 32)
        grab.move(330f, 150f, 48)
        assertEquals(Release.THROWN, grab.up(60))
        assertFalse(pet.anchored)
        pet.run(10)
        assertEquals(world.floor, pet.y, 0.5f)
    }

    @Test
    fun aTapIsNotADrag() {
        val pet = pet(world())
        val grab = PetGrab(pet)
        grab.down(200f, 760f, 0)
        grab.move(202f, 761f, 30)
        assertEquals(Release.TAP, grab.up(60))
        assertFalse(pet.anchored)
    }

    @Test
    fun aTravellingActFreesItFromItsPlace() {
        val pet = pet(world())
        pet.y = 300f
        pet.place()
        pet.perform("walk")
        assertFalse(pet.anchored)
        pet.run(5)
        assertEquals(pet.world.floor, pet.y, 0.5f)
    }

    @Test
    fun aNudgeStaysReadableWhileItChangesWhatItDoes() {
        val pet = pet(world())
        pet.announce("Sam ykhammem fik", 8f)
        pet.perform("tea")
        pet.run(7)
        assertEquals("Sam ykhammem fik", pet.say)
        pet.run(3)
        pet.perform("tea")
        assertTrue(pet.say in PetLines.getValue("tea"))
    }

    @Test
    fun twoNearEachOtherEventuallyChat() {
        val world = world()
        val a = pet(world, 150f)
        val b = pet(world, 210f)
        assertTrue((1..40).any { Pet.meet(a, b) })
        assertEquals("chat" to "chat", a.state to b.state)
        assertEquals(1f to -1f, a.dir to b.dir)
    }
}
