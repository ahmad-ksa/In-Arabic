package com.inarabic.translate

import com.inarabic.caption.Talk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class GamesTest
{
	init { Games.select("Grand Theft Auto VI") }

	/**
	 * Every line seen in the logs (src/test/resources/gta6_lines.txt) goes through the English fixes: only these
	 * may change, and only like this. A new fix that changes any other line fails the build.
	 */
	@Test fun englishFixesChangeOnlyTheirLines()
	{
		val expected = mapOf(
			"Dunk: We just gotta call Dr. Bil!" to "Dunk: We just gotta call Dr. Bill!",
			"Dunk: Right, right. l'm Dunk." to "Dunk: Right, right. I'm Dunk.",
			"Frankie: Look, just tip him out now, okay?" to "Frankie: Look, just tip him now, okay?",
			"Frankie: Martin said that you didn't tip him out last night." to "Frankie: Martin said that you didn't tip him last night.",
			"Frankie: l'm Frankie Delight." to "Frankie: I'm Frankie Delight.",
			"Getin Vicki'scar" to "Get in Vicki's car",
			"Goto Dunk'strailer" to "Go to Dunk's trailer",
			"Lucia: If I was you, l'd just quit." to "Lucia: If I was you, I'd just quit.",
			"Lucia: | try not to in public." to "Lucia: I try not to in public.",
			"Return toVicki'sroom" to "Return to Vicki's room",
			"Lucia: Did you not hear me say l'm taking this?" to "Lucia: Did you not hear me say I'm taking this?",
			"Local: Hey,'sup..." to "Local: Hey, What's up...",
			"Lucia: 'Sup with you two?" to "Lucia: What's up with you two?",
			"Lucia: Sup, girl, all good?" to "Lucia: What's up, girl, all good?",
			"Lucia: Sup, mama?" to "Lucia: What's up, mama?",
			"KEROSENE Lucia: She said you might be able to help me out with the ride." to "KEROSENE Lucia: She said you might be able to help me out with the car.",
			"Lucia: She said you might be able to help me out with the ride." to "Lucia: She said you might be able to help me out with the car.",
			"Moses: I don't know nothing about you 'cept you got a name, and a ride that ain't yours." to "Moses: I don't know nothing about you 'cept you got a name, and a car that ain't yours.",
			"Moses: Is that your ride?" to "Moses: Is that your car?",
			"Vicki: So if you happen to, you know, find a ride that speaks to you, or whatever," to "Vicki: So if you happen to, you know, find a car that speaks to you, or whatever,",
			"Lucia: Right, well | guess I'l come back later then." to "Lucia: Right, well I guess I'l come back later then.",
			"Bud: Aw, hell nah, l'm not high enough for this shit!" to "Bud: Aw, hell no, I'm not high enough for this shit!",
			"Bud: l've been constipated ever since." to "Bud: I've been constipated ever since.",
			"Goto" to "Go to",
			"Jason: AIl things considered, think I got pretty lucky." to "Jason: All things considered, think I got pretty lucky.",
			"Jason: Breakfast. Lu, l'm not falling for that again." to "Jason: Breakfast. Lu, I'm not falling for that again.",
			"Jenny: Yo! This your ride?" to "Jenny: Yo! This your car?",
			"Layla: I'l see you later, yeah? Bye!" to "Layla: I'll see you later, yeah? Bye!",
			"Local: Nah uh! That's my ride, motherfucker!" to "Local: No uh! That's my car, motherfucker!",
			"Locals: Try to run me down, l'll kill your ass!" to "Locals: Try to run me down, I'll kill your ass!",
			"Lucia: I think l've seen the guy in the visor working on an old Dominator out here," to "Lucia: I think I've seen the guy in the visor working on an old Dominator out here,",
			"Lucia: Right, well | guess I'l come back later then." to "Lucia: Right, well I guess I'll come back later then.",
			"Lucia: When you're all better l'm gonna need your help out here," to "Lucia: When you're all better I'm gonna need your help out here,",
			"Lucia: Yknow, if I were stuck out here, l'd jump off a bridge, too." to "Lucia: Yknow, if I were stuck out here, I'd jump off a bridge, too.",
			"Lucia: l'm ain't gonna stop you." to "Lucia: I'm ain't gonna stop you.",
			"Mechanic: Well, I'l see ya later then, 'cause you know I can't resist watchin y'all eat shit out there." to "Mechanic: Well, I'll see ya later then, 'cause you know I can't resist watchin y'all eat shit out there.",
			"Staff Member: 'Sup?" to "Staff Member: What's up?",
			"Staff Member: AIl yours!" to "Staff Member: All yours!",
			"Staff Member: Okay! | am! I am! Just, oh... fuck!" to "Staff Member: Okay! I am! I am! Just, oh... fuck!",
			"Stranger: I'l look for you." to "Stranger: I'll look for you.",
			"Wyman: l'm glad you guys made it! So, there's a merch stand" to "Wyman: I'm glad you guys made it! So, there's a merch stand",
			"lan: Ah, fuck!" to "Ian: Ah, fuck!",
			"lan: Dude, watch it!" to "Ian: Dude, watch it!",
			"ucia: Bye" to "Lucia: Bye",
			"wee-oh\" and l'm just there like, \"what the fuck!\"" to "wee-oh\" and I'm just there like, \"what the fuck!\"",
			"Jason: 'Kay, all good." to "Jason: Okay, all good.",
			"Stylist: 'Kay, well go around back." to "Stylist: Okay, well go around back.",
			"Vicki: but l'm telling you, this is our way out of Starlet." to "Vicki: but I'm telling you, this is our way out of Starlet.",
			"Boobie: 'Ey, lil' mama, what's your name?" to "Boobie: Hey, lil' mama, what's your name?",
			"Dancer: Because l got my girls taking care of them." to "Dancer: Because I got my girls taking care of them.",
			"Dre'Quan: 'Ey yo, hit me up whenever you wanna come to the club, a'ight?" to "Dre'Quan: Hey yo, hit me up whenever you wanna come to the club, alright?",
			"Dre'Quan: 'Ey, 'ey, 'ey, Sam, look, you got a good one here, man. Trust me." to "Dre'Quan: Hey, hey, hey, Sam, look, you got a good one here, man. Trust me.",
			"Dre'Quan: 'Ey, I know Lucia ain't gonna miss out on seeing my spot 'cause" to "Dre'Quan: Hey, I know Lucia ain't gonna miss out on seeing my spot 'cause",
			"Dre'Quan: 'Ey, listen, you see 'em round, they my people, a'ight?" to "Dre'Quan: Hey, listen, you see 'em round, they my people, alright?",
			"Dre'Quan: 'Ey, look, let's slide real quick, I'mma show you around.." to "Dre'Quan: Hey, look, let's slide real quick, I'mma show you around..",
			"Dre'Quan: 'Ey, look, let's slide real quick, I'mma show you around..." to "Dre'Quan: Hey, look, let's slide real quick, I'mma show you around...",
			"Dre'Quan: 'Ey, what up?" to "Dre'Quan: Hey, what up?",
			"Dre'Quan: Ay, I been working, dog. When you coming through?" to "Dre'Quan: Hey, I been working, dog. When you coming through?",
			"Dre'Quan: But these the friends | was talking about stayin' at the crib, man." to "Dre'Quan: But these the friends I was talking about stayin' at the crib, man.",
			"Guard: Unknown Language: And this fucking bitch, man. Fuck!" to "Guard: And this fucking bitch, man. Fuck!",
			"Guard: Unknown Language: Call everybody!" to "Guard: Call everybody!",
			"Guard: Unknown Language: Came a long way for you!" to "Guard: Came a long way for you!",
			"Guard: Unknown Language: Die!" to "Guard: Die!",
			"Guard: Unknown Language: Fuck you!" to "Guard: Fuck you!",
			"Guard: Unknown Language: God... I'm sweating.." to "Guard: God... I'm sweating..",
			"Guard: Unknown Language: Hold still!" to "Guard: Hold still!",
			"Guard: Unknown Language: In here! In here!" to "Guard: In here! In here!",
			"Guard: Unknown Language: In here, she's in here!" to "Guard: In here, she's in here!",
			"Guard: Unknown Language: Just two of them. What the fuck?!" to "Guard: Just two of them. What the fuck?!",
			"Guard: Unknown Language: Look, inside over there!" to "Guard: Look, inside over there!",
			"Guard: Unknown Language: Motherfuckers." to "Guard: Motherfuckers.",
			"Guard: Unknown Language: Okay they came to fight." to "Guard: Okay they came to fight.",
			"Guard: Unknown Language: Say your prayers, bitch!" to "Guard: Say your prayers, bitch!",
			"Guard: Unknown Language: Split them up, split them up!" to "Guard: Split them up, split them up!",
			"Guard: Unknown Language: Stay on the guy, the guy! Jason: Stay here, well hold 'em off." to "Guard: Stay on the guy, the guy! Jason: Stay here, well hold 'em off.",
			"Guard: Unknown Language: This is getting serious." to "Guard: This is getting serious.",
			"Guard: Unknown Language: What is wrong? Shoot! Shoot!" to "Guard: What is wrong? Shoot! Shoot!",
			"H5676R PTT Youngin\$: Man, fuck the bag!" to "H5676R PTT Youngins: Man, fuck the bag!",
			"Jason: S'up, man?" to "Jason: What's up, man?",
			"Jason: The fuck happened?" to "Jason: What the fuck happened?",
			"Jason: The fuck?" to "Jason: What the fuck?",
			"Local: I'm leaving. l'm leaving!" to "Local: I'm leaving. I'm leaving!",
			"Local: In Spanish: Asshole! Can't you see?" to "Local: Asshole! Can't you see?",
			"Local: In Spanish: What? Me?" to "Local: What? Me?",
			"Locals: 'Ey, 'ey, what the hell?" to "Locals: Hey, hey, what the hell?",
			"Locals: Ay! Yo, what the fuck?" to "Locals: Hey! Yo, what the fuck?",
			"Locals: In Spanish: Help! I'm being kidnapped!" to "Locals: Help! I'm being kidnapped!",
			"Locals: In Spanish: What the fuck! You could've killed me!" to "Locals: What the fuck! You could've killed me!",
			"Locals: The fuck is wrong with you?" to "Locals: What the fuck is wrong with you?",
			"Locals: The fuck you doin'?" to "Locals: What the fuck you doin'?",
			"Locals: The fuck's wrong with you?" to "Locals: What the fuck's wrong with you?",
			"Locals: jCabrón! The fuck are you doing?" to "Locals: jCabrón! What the fuck are you doing?",
			"Locals: ¡Cabrón! The fuck are you doing?" to "Locals: ¡Cabrón! What the fuck are you doing?",
			"Lucia: 'Ey!" to "Lucia: Hey!",
			"Lucia: 'Ey! 'Ey! Oh shit!" to "Lucia: Hey! Hey! Oh shit!",
			"Lucia: 'Ey, no ones gotta die. We just need the money, right?" to "Lucia: Hey, no ones gotta die. We just need the money, right?",
			"Lucia: Ay! Real good!" to "Lucia: Hey! Real good!",
			"Lucia: Ay! Real good! Security Guard: Oh shit, she dance?" to "Lucia: Hey! Real good! Security Guard: Oh shit, she dance?",
			"Lucia: You gonna cover me? I'll run for the road and grab us a ride." to "Lucia: You gonna cover me? I'll run for the road and grab us a car.",
			"Lucia: then l'm gonna call my mom." to "Lucia: then I'm gonna call my mom.",
			"PTT Youngin \$: 'Ey, it's police!" to "PTT Youngins: Hey, it's police!",
			"PTT Youngin \$: Man, fuck the bag!" to "PTT Youngins: Man, fuck the bag!",
			"PTT Youngin\$: 'Ey! 'Ey! This PTT, nigga, we out here with this shit.. PTT Youngin\$: What the fuck?" to "PTT Youngins: Hey! Hey! This PTT, nigga, we out here with this shit.. PTT Youngins: What the fuck?",
			"PTT Youngin\$: 'Ey! 'Ey! This PTT, nigga, we out here with this shit..." to "PTT Youngins: Hey! Hey! This PTT, nigga, we out here with this shit...",
			"PTT Youngin\$: 'Ey, it's police! PTT Youngin\$: What about the bag?" to "PTT Youngins: Hey, it's police! PTT Youngins: What about the bag?",
			"PTT Youngin\$: Light work!" to "PTT Youngins: Light work!",
			"PTT Youngin\$: Look at this shit, bruh!" to "PTT Youngins: Look at this shit, bro!",
			"PTT Youngin\$: Man, fuck the bag!" to "PTT Youngins: Man, fuck the bag!",
			"PTT Youngin\$: Oh shit.. Lucia: Damn." to "PTT Youngins: Oh shit.. Lucia: Damn.",
			"PTT Youngin\$: What about the bag?" to "PTT Youngins: What about the bag?",
			"PTT YounginS: Oh shit. Lucia: Damn." to "PTT Youngins: Oh shit. Lucia: Damn.",
			"Staff Member: Ay! Ay! I think you lost, chile.." to "Staff Member: Hey! Ay! I think you lost, chile..",
			"Staff Member: In Spanish: Your mama!" to "Staff Member: Your mama!",
			"Stranger: Ay! Where the shots at?" to "Stranger: Hey! Where the shots at?",
			"Tourists: The fuck is wrong with you?" to "Tourists: What the fuck is wrong with you?",
			"Workers: 'Ey! Yo! Stop, or Ill call the cops." to "Workers: Hey! Yo! Stop, or Ill call the cops.",
			"| Jason: Yeah, of course." to "I Jason: Yeah, of course.",
			"Boobie: 'Ey, you see the studio setup out there?" to "Boobie: Hey, you see the studio setup out there?",
			"Boobie: And that what these motherfuckers goin' be expecting. A'ight?" to "Boobie: And that what these motherfuckers goin' be expecting. Alright?",
			"Boobie: Don't be a bum-ass nigga, makin' bum money." to "Boobie: Don't be a bum nigga, makin' bum money.",
			"Boobie: Hell, fuck nah! How many hits you think came outta there," to "Boobie: Hell, fuck no! How many hits you think came outta there,",
			"Boobie: Man, ain't nobody forget about that lame-ass," to "Boobie: Man, ain't nobody forget about that lame,",
			"Boobie: Well, a'ight, then. I pay for top quality shit." to "Boobie: Well, alright, then. I pay for top quality shit.",
			"Dancer: You tryin' to see some ass or nah?" to "Dancer: You tryin' to see some ass or no?",
			"Dook: A'ight, take it easy." to "Dook: Alright, take it easy.",
			"Dook: Charming-ass nigga!" to "Dook: Charming nigga!",
			"Dook: Hey, don't talk to me with your buttery-ass mouth, man." to "Dook: Hey, don't talk to me with your buttery mouth, man.",
			"Dook: Whatever, electric-boogaloo-ass-nigga!" to "Dook: Whatever, electric-boogaloo-nigga!",
			"Dre'Quan: 'Ey, come on, man, let's go check out Boobie. That shit dope though, ain't it, huh?" to "Dre'Quan: Hey, come on, man, let's go check out Boobie. That shit dope though, ain't it, huh?",
			"Dre'Quan: 'Ey, look, we should go another way, man. I don't know them dudes." to "Dre'Quan: Hey, look, we should go another way, man. I don't know them dudes.",
			"Dre'Quan: 'Ey, my homie said he fuck with the old hook," to "Dre'Quan: Hey, my homie said he fuck with the old hook,",
			"Dre'Quan: 'Ey, that boy 'bout to smoke they ass! See that?" to "Dre'Quan: Hey, that boy 'bout to smoke they ass! See that?",
			"Dre'Quan: 'Ey, this way.." to "Dre'Quan: Hey, this way..",
			"Dre'Quan: 'Ey. Just like you taught me." to "Dre'Quan: Hey. Just like you taught me.",
			"Dre'Quan: A'ight shit, man. Come on, let's go. Yeah." to "Dre'Quan: Alright shit, man. Come on, let's go. Yeah.",
			"Dre'Quan: A'ight, I got you." to "Dre'Quan: Alright, I got you.",
			"Dre'Quan: A'ight, I know where we at, we almost there." to "Dre'Quan: Alright, I know where we at, we almost there.",
			"Dre'Quan: A'ight, Ty, we out." to "Dre'Quan: Alright, Ty, we out.",
			"Dre'Quan: A'ight, for sure. I'll be waiting" to "Dre'Quan: Alright, for sure. I'll be waiting",
			"Dre'Quan: A'ight, look. C'mon, we're here." to "Dre'Quan: Alright, look. C'mon, we're here.",
			"Dre'Quan: A'ight, man." to "Dre'Quan: Alright, man.",
			"Dre'Quan: A'ight." to "Dre'Quan: Alright.",
			"Dre'Quan: Ah bruh!" to "Dre'Quan: Ah bro!",
			"Dre'Quan: Ah, nah, it's all good, man, it's all good." to "Dre'Quan: Ah, no, it's all good, man, it's all good.",
			"Dre'Quan: Aw, nah, look, it's all good." to "Dre'Quan: Aw, no, look, it's all good.",
			"Dre'Quan: Ay, Jay, show 'em somethin'." to "Dre'Quan: Hey, Jay, show 'em somethin'.",
			"Dre'Quan: Bruh, that's how you wanna move?" to "Dre'Quan: Bro, that's how you wanna move?",
			"Dre'Quan: Bruh, you know what you gettin' into right now?" to "Dre'Quan: Bro, you know what you gettin' into right now?",
			"Dre'Quan: Homeboy from way back. He just moved to the city." to "Dre'Quan: Homie from way back. He just moved to the city.",
			"Dre'Quan: I've been a'ight. What's good with you though, dog?" to "Dre'Quan: I've been alright. What's good with you though, dog?",
			"Dre'Quan: Look, this my homeboy, just got excited, you know?" to "Dre'Quan: Look, this my homie, just got excited, you know?",
			"Dre'Quan: Man, you know.. 'ey... damn, Dook!" to "Dre'Quan: Man, you know.. hey... damn, Dook!",
			"Dre'Quan: Man, you know... 'ey.. damn, Dook!" to "Dre'Quan: Man, you know... hey.. damn, Dook!",
			"Dre'Quan: Nah, I wouldn't make you come all the way out here just" to "Dre'Quan: No, I wouldn't make you come all the way out here just",
			"Dre'Quan: Nah, I wouldn't make you come all the way out here just to hear that." to "Dre'Quan: No, I wouldn't make you come all the way out here just to hear that.",
			"Dre'Quan: Nah, oh. bruh, okay, but like, what happened?" to "Dre'Quan: No, oh. bro, okay, but like, what happened?",
			"Dre'Quan: Nah, you looking prosperous, though." to "Dre'Quan: No, you looking prosperous, though.",
			"Dre'Quan: Not just any club, bruh, my club!" to "Dre'Quan: Not just any club, bro, my club!",
			"Dre'Quan: This ain't some Keys-ass steal a fish type shit." to "Dre'Quan: This ain't some Keys steal a fish type shit.",
			"Dre'Quan: Yeah, look, this my homeboy Jay, man." to "Dre'Quan: Yeah, look, this my homie Jay, man.",
			"Dre'Quan: Yeah, nah, we like, business partners now. I'm managing artists." to "Dre'Quan: Yeah, no, we like, business partners now. I'm managing artists.",
			"Dre'Quan: Yeah... yeah... nah, he.. definitely different for sure." to "Dre'Quan: Yeah... yeah... no, he.. definitely different for sure.",
			"Dre'Quan: Yeah... yeah... nah, he... definitely different for sure." to "Dre'Quan: Yeah... yeah... no, he... definitely different for sure.",
			"Dre'Quan: Yo, Dook! Next time I see you, we're going for a run, a'ight?" to "Dre'Quan: Yo, Dook! Next time I see you, we're going for a run, alright?",
			"Dre'Quan: so we gonna lock that one in, a'ight?" to "Dre'Quan: so we gonna lock that one in, alright?",
			"Getback toDre's car" to "Getback to Dre's car",
			"Kolt & Associates: A'ight, I don't wanna hear shit out your mouth 'cept \"here's all mny fuckin' money\"." to "Kolt & Associates: Alright, I don't wanna hear shit out your mouth 'cept \"here's all mny fuckin' money\".",
			"Local: 'Ey, listen to yo' man!" to "Local: Hey, listen to yo' man!",
			"Local: A'ight!" to "Local: Alright!",
			"Local: In Spanish: Fuck you!" to "Local: Fuck you!",
			"Local: What backwards-ass country you learn to drive in? bet it was Europe!" to "Local: What backwards country you learn to drive in? bet it was Europe!",
			"Local: Yeah, that's right! That's right! You bum-ass-niggas going to jail!" to "Local: Yeah, that's right! That's right! You bum-niggas going to jail!",
			"Locals: 'Ey, hello? I ain't even no snitch for real, but y'all might wanna like.. I don't know get a cop down here or somethin'." to "Locals: Hey, hello? I ain't even no snitch for real, but y'all might wanna like.. I don't know get a cop down here or somethin'.",
			"Locals: Ay!" to "Locals: Hey!",
			"Locals: Nah, fuck that, we out." to "Locals: No, fuck that, we out.",
			"Locals: We can just forget about this and grab a beer. 'Kay?" to "Locals: We can just forget about this and grab a beer. Okay?",
			"Locals: What the fuck do people be going through, bruh." to "Locals: What the fuck do people be going through, bro.",
			"Locals: You duckling-ass bitch, I see you following me." to "Locals: You duckling bitch, I see you following me.",
			"Locals: You duckling-ass bitch, I see you following me. Cut that shit out!" to "Locals: You duckling bitch, I see you following me. Cut that shit out!",
			"Lucia: Nah, but you could drop me off in town." to "Lucia: No, but you could drop me off in town.",
			"Lucia: Nah, no way. It was Linda!" to "Lucia: No, no way. It was Linda!",
			"Moses: A'ight. You all set. That one's free, the next one you pay for." to "Moses: Alright. You all set. That one's free, the next one you pay for.",
			"Security Guard: Yo, fuck off, bruh." to "Security Guard: Yo, fuck off, bro.",
			"Staff Member: Yeah, nah! See this? Take a good hard look." to "Staff Member: Yeah, no! See this? Take a good hard look.",
			"Stranger: 'Ey, fuck you, bitch! Keep runnin' yo' mouth." to "Stranger: Hey, fuck you, bitch! Keep runnin' yo' mouth.",
			"Stranger: A'ight fool, I'm waitin' on y'all." to "Stranger: Alright fool, I'm waitin' on y'all.",
			"Tourists: 'Ey... don't you fuckin' touch her!" to "Tourists: Hey... don't you fuckin' touch her!",
			"Tourists: In Spanish: Motherfucker!" to "Tourists: Motherfucker!",
			"Tyrone: 'Cause he's smelling a lot like a fed right now. No. Nah." to "Tyrone: 'Cause he's smelling a lot like a fed right now. No. No.",
			"Tyrone: 'Ey, show him that." to "Tyrone: Hey, show him that.",
			"Tyrone: A'ight, so, this shit so pure.." to "Tyrone: Alright, so, this shit so pure..",
			"Tyrone: A'ight, so, this shit so pure..." to "Tyrone: Alright, so, this shit so pure...",
			"Tyrone: A'ight, so, this shit so pure... it's worth more than I sel it for." to "Tyrone: Alright, so, this shit so pure... it's worth more than I sel it for.",
			"Tyrone: A'ight." to "Tyrone: Alright.",
			"Tyrone: A'ight. A'ight." to "Tyrone: Alright. Alright.",
			"Tyrone: Blessed and highly favored, bruh. I didn't expect to see you." to "Tyrone: Blessed and highly favored, bro. I didn't expect to see you.",
			"Tyrone: C'mon, bruh, that's his teeth." to "Tyrone: C'mon, bro, that's his teeth.",
			"Tyrone: Yo, D, this fool a fed? Nah, nah, lemme- I just told you-" to "Tyrone: Yo, D, this fool a fed? No, no, lemme- I just told you-",
			"Tyrone: in the house with that shit. Nah, man." to "Tyrone: in the house with that shit. No, man.",
			"Vicki: And then pay your dumb-ass fee," to "Vicki: And then pay your dumb fee,",
			"Vagrants: Could l get some change, Miss Lady?" to "Vagrants: Could I get some change, Miss Lady?",
			"Vagrants: Man, l'm crashing and got the IAA all over me." to "Vagrants: Man, I'm crashing and got the IAA all over me.",
			"Vicki: After l'm done tipping out Martin's useless ass," to "Vicki: After I'm done tipping Martin's useless ass,",
			"Vicki: But can you drive? 'Cause l'm a little..." to "Vicki: But can you drive? 'Cause I'm a little...",
			"Vicki: I'm gonna tip out the DJ, tip out the doorman." to "Vicki: I'm gonna tip the DJ, tip the doorman.",
			"Vicki: I'm gonna tip out the bar, and then I'm gonna tip out the waitress," to "Vicki: I'm gonna tip the bar, and then I'm gonna tip the waitress,",
			"Vicki: and you know what l'm gonna do with the rest?" to "Vicki: and you know what I'm gonna do with the rest?",
			"etin Vicki'scar" to "etin Vicki's car")
		val lines = javaClass.classLoader!!.getResource("gta6_lines.txt")!!.readText().lines().filter { it.isNotBlank() }
		for(l in lines) assertEquals(l, expected[l] ?: l, Games.english(l))
	}

	@Test fun correctedLineByWhomItIsSaidTo()
	{
		assertEquals("لوسيا: مرحبًا. كيف تشعر؟", Games.fix("Lucia: Hey. How you feeling?", 'm'))
		assertEquals("لوسيا: مرحبًا. كيف تشعرين؟", Games.fix("Lucia: Hey. How you feeling?", 'f'))
		// «Hey!» calling out, not «مهلا»; the passer-by's name written
		assertEquals("أحد السكان: هيه! انتبه.", Games.fix("Local: Hey! Watch it!", 'm'))
		// not known to whom: the usual one
		assertEquals("دنك: هل ما زلتِ ستوصلينني إلى البيت؟", Games.fix("Dunk: Are you still taking me home?", null))
		// glued words read apart first
		assertEquals("اذهب إلى مقطورة دنك", Games.fix("Goto Dunk'strailer", null))
		assertEquals("لوسيا: أحاول ألا أفعل ذلك أمام الناس.", Games.fix("Lucia: | try not to in public.", null))
		assertNull(Games.fix("Lucia: Something new.", 'f'))
	}

	@Test fun whoIsSpokenTo()
	{
		val t = Talk()
		assertEquals(listOf<Char?>(null), t.plan(listOf("Jason: Like I got shot."), 0))
		// Lucia answers Jason: to a man
		assertEquals(listOf<Char?>('m'), t.plan(listOf("Lucia: Well, these should help."), 2000))
		// Vicki, then Lucia in the same text: Lucia to Vicki, a woman; a task line: nobody
		assertEquals(listOf<Char?>('f', 'f', null), t.plan(listOf("Vicki: Hey.", "Lucia: Hey.", "Go to Delights"), 4000))
	}

	@Test fun wordSaidWrongInManyLines()
	{
		// «Yo» «Hey.» «Oh, shit.» «dude» «watch it» as they are meant
		assertEquals("هيه. كيف عرفت؟", Games.words("Dunk: Yo. How you know?", "يو. كيف عرفت؟"))
		assertEquals("أهلًا. أنت بخير؟", Games.words("Lucia: Hey. You okay?", "يا. أنت بخير؟"))
		assertEquals("تبًا. أنظر إليك.", Games.words("Jason: Oh, shit. Look at you.", "يا للقرف. أنظر إليك."))
		assertEquals("هذا القرف", Games.words("Bud: I'm not high enough for this shit!", "هذا القرف"))
		assertEquals("الرجل، انتبه!", Games.words("Ian: Dude, watch it!", "المتأنق، مشاهدته!"))
		// two words together: «you good?», «Come on!», «fuck off», «Bye»
		assertEquals("لوسيا: أنت بخير؟", Games.words("Lucia: You good?", "لوسيا: أنت جيد؟"))
		assertEquals("أنت اه... هل تجيد هذا الشيء؟", Games.words("Moses: You, uh... you good at that kinda thing?", "أنت اه... هل تجيد هذا الشيء؟"))
		assertEquals("إذهب! هيا!", Games.words("Lucia: Go, go, go! Come on!", "إذهب! تعال!"))
		assertEquals("هيا إذن! تعال واحصل عليه!", Games.words("Addict: Come on then, bitch! Come and get it!", "هيا إذن! تعال واحصل عليه!"))
		assertEquals("المدمن: اغرب عن وجهي!", Games.words("Addict: Fuck off!", "المدمن: اخرس!"))
		assertEquals("أراك لاحقًا! مع السلامة!", Games.words("Layla: I'll see you later, yeah? Bye!", "أراك لاحقًا! الوداع!"))
		// a remembered translation of lines under each other: each line by its own English
		assertEquals("لوسيا: أهلًا!\nاذهب إلى فيكي", Games.wordsLines("Lucia: Hey.\nGo to Vicki", "لوسيا: مهلا!\nاذهب إلى فيكي"))
		// «yo'» is «your»: not a call
		assertEquals("يو", Games.words("Workers: I'll catch yo' ass", "يو"))
		// «fucking» is not «سخيف», the cash «register» is not «السجل»
		assertEquals("ما هي الصفقة لعين الخاص بك؟", Games.words("Local: What's your fucking deal?", "ما هي الصفقة سخيف الخاص بك؟"))
		assertEquals("هل لديك مشكلة لعينة؟", Games.words("Local: You got a fuckin' problem?", "هل لديك مشكلة سخيفة؟"))
		assertEquals("هذا سخيف", Games.words("Lucia: That's silly as fuck, fucking hell", "هذا سخيف"))
		assertEquals("المال في الصندوق", Games.words("Staff Member: The money is in the register", "المال في السجل"))
		assertEquals("أفرغ الصناديق", Games.words("Lucia: Okay, dump those registers", "أفرغ السجلات"))
		assertEquals("سجل سيارتك", Games.words("Register your new personal vehicle", "سجل سيارتك"))
		assertEquals("أهلًا يا أولاد.", Games.words("Lucia: Hey, boys.", "مهلا يا أولاد."))
		assertEquals("هيه! انتبه.", Games.words("Zach: Hey! Watch it.", "مهلا! انتبه."))
		// «Hey, hey! Easy», «Hey, wait»: «مهلا» is right there
		assertEquals("مهلا، مهلا! بهدوء.", Games.words("Frankie: Hey, hey! Easy with that.", "مهلا، مهلا! بهدوء."))
		assertEquals("مهلا، انتظر", Games.words("Local: Hey, wait, wait", "مهلا، انتظر"))
		// no «Hey» at the start: nothing changes
		assertEquals("مهلا، هل كانت", Games.words("Vagrants: Wait, was it", "مهلا، هل كانت"))
	}

	@Test fun namesSpeltOneWay()
	{
		assertEquals("دنك: صحيح. أنا دنك.", Glossary.arabicNames("دونك: صحيح. أنا دانك."))
		assertEquals("اذهب إلى ديلايتس", Glossary.arabicNames("اذهب إلى المسرات"))
		assertEquals("قال جيسون", Glossary.arabicNames("قال جايسون"))
		assertEquals("موزس: هل هذه سيارتك؟", Glossary.arabicNames("موسى: هل هذه سيارتك؟"))
		// VI Translator's names, under the game file's own (موزس stays), the longest at each place, a sentence's dot kept
		assertEquals("آيب: مرحبًا", Glossary.arabicNames("Abe: مرحبًا"))
		assertEquals("اذهب إلى بورت جيلهورن.", Glossary.arabicNames("اذهب إلى Port Gellhorn."))
		assertEquals("آيب" to "Hi.", Games.label("Abe: Hi."))
		assertEquals("موزس", Games.GTA6.names["moses"])
		// who speaks, from VI Translator's names: a woman, a man, a role that says a woman, Lucia as sometimes read
		assertEquals(true, Games.person("Wendy")?.female)
		assertEquals(false, Games.person("Hank")?.female)
		assertEquals(true, Games.person("Andy")?.female) // a woman in the game, not the man's name
		assertEquals(true, Games.person("Bailey")?.female); assertEquals(false, Games.person("Sandy")?.female) // as the wikis say
		assertEquals('f', Games.crowdGender("Mother"))
		assertEquals(true, Games.crowd("Bank Teller"))
		assertSame(Games.person("lucia"), Games.person("Lucip"))
		assertEquals("ar-LB-LaylaNeural", Games.person("Lucia")?.voice)
		// VI Translator's menus and help, as they wrote them
		assertEquals("انتهى أمرك", Games.menu("WASTED", true))
		assertEquals("إعادة المحاولة من نقطة الحفظ", Games.menu("Retry checkpoint", true))
		assertEquals(null, Games.menu("Where are you going?", true))
		// who can take a task, with the game's letter in a circle read before it, with VI Translator's menus off too
		assertEquals("لجيسون فقط", Games.menu("J Jason only", false))
		assertEquals("للوسيا فقط", Games.menu("Lucia only", false))
		assertEquals("لجيسون ولوسيا مع بعض", Games.menu("J & L Jason & Lucia", false))
	}

	@Test fun speakerNameWrittenNotTranslated()
	{
		assertEquals("أحد السكان" to "Hey, find me later.", Games.label("Local: Hey, find me later."))
		assertEquals("دنك" to "No, why?", Games.label("Dunk: No, why?"))
		// letters read with the name from the picture behind it: the name is still Dunk's
		assertEquals("دنك" to "We just gotta call Dr. Bill!", Games.label("LRI Dunk: We just gotta call Dr. Bill!"))
		assertEquals("uncle raul", Games.split("Uncle Raul: Not now.").first)
		assertNull(Games.label("Go to Delights"))
		// a gang's name with «&»
		assertEquals("كولت وشركاه" to "Quit fuckin' stallin'! Let's go!", Games.label("Kolt & Associates: Quit fuckin' stallin'! Let's go!"))
	}

	@Test fun wordsReadWithANameAreNotPartOfIt()
	{
		assertEquals("Shanese", Games.speakerName("SIMPSON GELLHOS Shanese"))
		assertEquals("shanese" to "She's only uptight", Games.split("SIMPSON GELLHOS Shanese: She's only uptight"))
		assertEquals("Shanese", com.inarabic.voice.DubLines.speaker("SIMPSON GELLHOS Shanese: She's only uptight"))
		// a name the game knows whole stays whole
		assertEquals("Kolt & Associates", Games.speakerName("Kolt & Associates"))
		assertEquals("Staff Member", Games.speakerName("Staff Member"))
	}

	@Test fun twoNewWordFixes()
	{
		assertEquals("بيت بوبي", Games.words("Dre'Quan: They stayin' over at Boobie's crib, too.", "سرير بوبي"))
		assertEquals("أعمل، يا صاحبي.", Games.words("Dre'Quan: I been working, dog.", "أعمل، يا كلب."))
		assertEquals("كلب لطيف", Games.words("Jason: Hm... cute dog.", "كلب لطيف"))
		assertEquals("طبعًا!", Games.words("Lucia: Hell yeah!", "الجحيم نعم!"))
		assertEquals("اخرس!", Games.words("Lucia: Shut the fuck up!", "اصمت اللعنة!"))
		assertEquals("ptt youngins" to "Man, fuck the bag!", Games.split(Games.ocr("PTT Youngin \$: Man, fuck the bag!")))
		assertEquals("PTT Youngins", com.inarabic.voice.DubLines.speaker("PTT Youngin\$: Light work!"))
	}

	@Test fun passersByHaveNoVoiceOfTheirOwn()
	{
		org.junit.Assert.assertTrue(Games.crowd("Local") && !Games.crowd("Lucia") && !Games.crowd(null))
		assertNull(Games.crowdGender("Local"))
		org.junit.Assert.assertTrue(Games.crowd("Kolt & Associates") && Games.crowd("Staff Member"))
	}

	@Test fun namesSaidWithVowelMarks() = assertEquals("أنا دَنْك", Games.forVoice("أنا دنك"))
}
