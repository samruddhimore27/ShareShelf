package com.example.shareself

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun validCollegeEmails_areAccepted() {
        assertTrue(ShareShelfUtils.isCollegeEmail("student@iiitl.ac.in"))
        assertTrue(ShareShelfUtils.isCollegeEmail("user.name123@iiitl.ac.in"))
        assertTrue(ShareShelfUtils.isCollegeEmail("STUDENT@IIITL.AC.IN"))
        assertTrue(ShareShelfUtils.isCollegeEmail("Student@Iiitl.Ac.In"))
        assertTrue(ShareShelfUtils.isCollegeEmail("  student@iiitl.ac.in  "))
    }

    @Test
    fun unauthorizedDomains_areRejected() {
        assertFalse(ShareShelfUtils.isCollegeEmail("user@gmail.com"))
        assertFalse(ShareShelfUtils.isCollegeEmail("student@yahoo.com"))
        assertFalse(ShareShelfUtils.isCollegeEmail("user@outlook.com"))
        assertFalse(ShareShelfUtils.isCollegeEmail("user@hotmail.com"))
        assertFalse(ShareShelfUtils.isCollegeEmail("user@othercollege.edu"))
    }

    @Test
    fun spoofedOrMalformedDomains_areRejected() {
        assertFalse(ShareShelfUtils.isCollegeEmail("user@fakeiiitl.ac.in"))
        assertFalse(ShareShelfUtils.isCollegeEmail("user@not-iiitl.ac.in"))
        assertFalse(ShareShelfUtils.isCollegeEmail("user@iiitl.ac.in.fake.com"))
        assertFalse(ShareShelfUtils.isCollegeEmail("user@iiitl.ac.in.attacker.org"))
        assertFalse(ShareShelfUtils.isCollegeEmail("@iiitl.ac.in"))
        assertFalse(ShareShelfUtils.isCollegeEmail(""))
        assertFalse(ShareShelfUtils.isCollegeEmail("   "))
        assertFalse(ShareShelfUtils.isCollegeEmail(null))
    }
}
