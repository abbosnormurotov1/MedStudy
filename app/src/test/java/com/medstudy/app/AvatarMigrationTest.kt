package com.medstudy.app
import org.junit.Assert.*
import org.junit.Test
class AvatarMigrationTest {
 @Test fun legacyAndUnknownProfilesReceiveAValidPortrait() {
  assertEquals("portrait_2", MedStudyAvatars.normalize("👩‍⚕️"))
  assertEquals("portrait_1", MedStudyAvatars.normalize("🧬"))
  assertEquals("portrait_1", MedStudyAvatars.normalize("unknown"))
  for (value in MedStudyAvatars.options) assertEquals(value, MedStudyAvatars.normalize(value))
 }
}
