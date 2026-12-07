# A personal note about this project

It's 3 AM while I'm writing this, so forgive me if this comes out a little more personal, disorganized, or unnecessarily long than the rest of the documentation.

Actually, knowing me, it's probably going to be all three.

I want to get something out of the way first: I know what this project is. I'm not going to pretend that Artillery Optics is some extraordinary feat of software engineering, the next great advancement in computer science, or a masterpiece that will be studied by future generations of programmers.

It isn't.

A good portion of the code in this repository was written with AI assistance. Some of it was carefully reviewed, some of it was rewritten, some of it was tested, some of it was probably rewritten again because the previous version decided that basic arithmetic was optional, and some of it... well, it works, and at this hour I'm choosing not to question why.

This is a hobby project. Something I put together in my spare time because I wanted to. Because I had an idea, thought it would be interesting to implement, and decided to see how far I could take it. I've spent a considerable amount of time working on it, making decisions, fixing things, breaking other things, and occasionally wondering why I decided to do any of this in the first place.

But I'm under no illusion that every line of code represents some extraordinary human achievement. I know perfectly well that there are people out there who could write better implementations of most of these systems before I've even finished explaining what I want them to do.

And that's fine. That's actually part of the reason I'm sharing the source.

I don't want this to be something that sits on my computer forever, only accessible to me. I want people to be able to look at it, learn from it, experiment with it, take the parts they like, throw away the parts they don't, and hopefully make something better.

---

## Please make backups. Seriously.

**I AM NOT RESPONSIBLE FOR YOUR 10,000-DAY WORLD. PLEASE MAKE BACKUPS.**

This is a development-stage Minecraft mod. Things can break. Updates can introduce bugs. Data formats can change. Minecraft can crash. Other mods can behave unexpectedly. Experimental features can behave strangely, and sometimes an issue may be caused by an interaction I could never have reproduced on my own machine.

I would feel absolutely terrible if someone lost a world they'd spent years building because of an issue in my little project.

Please make backups before installing updates, especially major ones. Keep old versions around if you care about preserving a world. Do not use your only copy of a world as a test environment.

I cannot resurrect your world. I am not a necromancer. I barely understand Java.

## A few important things about the project

### The documentation may be wrong. I'm sorry.

I try to keep the documentation up to date. I really do.

Unfortunately, sometimes I spend several hours implementing something, testing it, fixing three unrelated bugs, and then completely forget that I was supposed to update the documentation.

Sometimes the code changes. Sometimes the documentation changes. Sometimes neither changes for months.

If something in the documentation contradicts what the mod actually does, please tell me. Don't silently assume the documentation is correct. And don't assume the implementation is correct either.

Ideally, they're both correct. Ideally.

### Experimental features are experimental

Some features exist because I wanted to experiment with an idea. Some are prototypes. Some are temporary implementations waiting for a proper replacement.

Not everything in this repository is polished, finished, or even particularly elegant.

If you find something strange, it might be a bug. It might be an unfinished feature. It might be an intentional compromise.

Sometimes even I have to check.

### I do not know everything

Some code is written because I understand it. Some is written because I researched it. Some is written because an AI suggested it and I reviewed it. Some is written because I had an idea at 2 AM and decided to find out whether it was possible.

And sometimes, I discover that I misunderstood something. That's development.

A good portion of this project was developed with AI assistance. That does not mean every generated suggestion was accepted blindly, nor does it mean every accepted implementation is correct. I make design decisions, review changes, test what I can, and decide what belongs in the project. I also make mistakes. AI makes mistakes. Sometimes we make them together, which is a particularly efficient way to create a problem that takes three hours to understand.

Please don't assume that generated code is automatically correct just because it compiles. Please don't assume that my review makes it infallible either.

### This is not a corporation

There is no company behind Artillery Optics. There is no office. There are no employees. There is no development department, QA department, legal department, community manager, or dedicated infrastructure team.

There's one person, a computer, a questionable amount of determination, and a rubber duck.

There is barely a management structure for the project itself.

### I have a life outside this repository. Allegedly.

I might take a while to respond.

Sometimes I'm busy. Sometimes I'm studying. Sometimes I'm working on something else. Sometimes I simply don't feel like opening an IDE that day.

This is not a commercial project, and I don't have a support team waiting behind a ticket queue. Please don't expect commercial support, guaranteed response times, or immediate hotfixes.

Please don't interpret a delayed response as hostility or disinterest. I appreciate every report and contribution, even if it takes me a while to get around to it.

And please remember that there's a person on the other side of the issue tracker. Be patient with me, and I'll do my best to be patient with you.

I will read your issue. I will try to understand your problem. I will probably stare at it for a while. I might even fix it.

I cannot promise that I will do any of those things quickly.

---

## About redistribution, and one personal request

I genuinely don't care if you fork the repository, change the name, remove my branding, rewrite half the codebase, replace the entire architecture, or turn it into something I wouldn't even recognize. If you can make something better out of this project, then wonderful. Seriously. I'd be happy to see it.

I don't even particularly care if you forget where it came from. I'm not releasing this because I expect recognition, compensation, or some sort of permanent monument to my questionable Java programming decisions.

But I would be rather disappointed to find out someone was selling an exact copy of it.

And I mean an exact copy. The same source, the same functionality, the same project, perhaps with a different name and a slightly different logo slapped on top. Something that someone could have obtained by visiting this repository, downloading the source, and building it themselves.

Why?

Because I don't think people should have to pay for something that was already given away freely, especially when the person charging them hasn't meaningfully contributed anything to it.

I'm not talking about someone building a larger project that happens to incorporate Artillery Optics. I'm not talking about someone spending weeks rewriting it, adding features, maintaining compatibility, providing support, or turning it into something genuinely new. That's their work. Their time. Their effort. If someone wants to charge for that, I have absolutely no objection.

I'm talking about taking something that already exists, making little to no meaningful changes, putting a price tag on it, and presenting it as a product worth paying for.

And perhaps I'm being naive here, but I find that rather difficult to justify.

I know how much of this project was generated with AI. I know what I contributed, and I know what I didn't. I know that some of the implementation work was effectively delegated to a machine, even if the decisions about what to build, how it should behave, and whether the resulting code was acceptable were still mine.

I'm not ashamed of that. AI-assisted development is simply part of how I work on this project. But I'm also not going to pretend that I spent hundreds of hours personally writing every single method, class, and line of code.

So why would someone else take that same code, put it behind a price tag, and pretend that there's some additional value in the mere act of distributing it?

I don't know. Maybe I'm missing something. Maybe someone will have a perfectly reasonable explanation. But from where I'm sitting, it just feels dishonest.

And if you've paid someone for an unmodified copy of Artillery Optics, then I'm genuinely sorry. You didn't need to. You could have obtained the original source here, for free. I didn't ask anyone to pay for it, and I certainly don't want people thinking they need to buy a copy from somebody else.

Please don't mistake this for me trying to dictate what people can and cannot do with the project, though.

I'm releasing Artillery Optics under **CC0 1.0 Universal**. I understand what that means. I know that it permits commercial redistribution. I know that someone can legally take this repository, make an exact copy, and sell it without asking me for permission.

That's intentional.

I'm not going to release something under a public-domain dedication and then turn around and pretend that I can impose restrictions that contradict the very permissions I've granted. That would be rather ridiculous, wouldn't it?

You are free to use this software. You are free to modify it. You are free to redistribute it, incorporate it into commercial projects, sell derivatives, or do just about anything else that CC0 permits.

I'm not going to chase people around demanding that they credit me. I'm not going to demand a cut of their profits. I'm not going to insist that every fork preserve the original branding or that every modification be published.

I just have one request.

**Please don't sell an exact copy of this project to someone who doesn't know any better.**

Not because I think I'm entitled to control what happens to it. Not because I think my work is worth more than someone else's. And certainly not because I believe that AI-generated code should somehow be treated as sacred intellectual property.

I just think there's a difference between making something out of freely available work and charging someone for the privilege of obtaining something that was already freely available in the first place.

I'd much rather wake up one day and find that someone has taken this questionable pile of Java, rebuilt half of it, added features I never thought of, fixed all the things I got wrong, and released something genuinely better.

Anyway, I realize the irony of writing several paragraphs about how nobody should charge money for an exact copy of a project that I'm explicitly releasing under a licence that allows exactly that.

I'm aware. I promise.

I'm also aware that this entire section is probably longer than it needs to be, that nobody is obligated to agree with me, and that there's a non-zero chance that the only person who will read all of this is me, three months from now, wondering why I thought it was a good idea to write an essay in the README at three in the morning.

But I'd rather say it anyway.

---

## PLEASE OPEN AN ISSUE

Seriously. Please.

I cannot test literally everything.

I have one computer, one Minecraft instance, one set of mods, and a frankly questionable amount of free time. I cannot possibly account for every hardware configuration, mod combination, world setup, server environment, or obscure interaction that might cause something to break.

If something doesn't work, **PLEASE OPEN AN ISSUE.**

I mean it.

Found a bug? Open an issue.

Something crashes? Open an issue.

A feature behaves differently from what the documentation says? Open an issue.

Something works on your machine but not on your friend's? OPEN AN ISSUE.

Found something that makes absolutely no sense? You guessed it. Open an issue.

You don't need to know how to fix it. You don't need to understand the source code. You don't need to arrive with a complete diagnosis and a perfectly isolated reproduction case. If you can provide logs, screenshots, steps to reproduce, or even just a description of what happened, that's already a massive help.

And please, don't assume that someone else has already reported it. Check if you want, but if you can't find an existing report, make one!

I would much rather have ten duplicate reports about the same issue than have one important bug go completely unnoticed because everyone assumed somebody else would report it.

I cannot promise an immediate fix. I cannot promise that every suggestion will be implemented. I cannot even promise that I'll immediately understand what went wrong.

But I can promise that I'll read it.

This is a hobby project. I'm not a development team. I'm not a QA department. I'm one person trying to make something work across an ecosystem that has approximately seventeen million ways to break itself.

**PLEASE HELP ME TEST THIS THING.**

Your bug reports are not an inconvenience. They're not annoying. They're not a waste of my time.

They're one of the few ways I can find out what happens when this project leaves my computer and encounters the rest of the world.

So please. Open an issue.

I'd genuinely appreciate it.

And one last thing: **write as much or as little as you want.**

Seriously. If your issue is a single sentence, that's fine. If it's three paragraphs, that's fine. If it's an entire essay documenting every step you took, every error you encountered, and your personal descent into madness while trying to reproduce the problem, that's also fine.

I'm not going to judge you for how much you write.

That said, if you submit something along the lines of "doesn't work lol", please expect follow-up questions. I need *some* information to work with!

Don't worry about making your report sound professional, either. Just explain what happened, what you expected to happen, and anything you think might be relevant. Even if you're not entirely sure what matters, include it anyway. I'd rather have too much information than not enough.

We're figuring this out together. I'm not expecting you to arrive with all the answers. That's kind of my job.

## There are no stupid questions. There are, however, very confusing ones.

If you're new to Minecraft modding, Java, Git, or programming in general, you're welcome here.

You don't need to understand the entire project before opening an issue or asking a question. You don't need to know what a mixin is, why Gradle is complaining, or why Java has decided that your perfectly reasonable request constitutes a crime.

Ask.

I might not know the answer. I might have to investigate. We might both end up learning something.

That's fine.

## If you're here to help, you're already helping

Not everyone needs to contribute code.

- Reporting a bug helps.
- Correcting documentation helps.
- Testing a feature helps.
- Asking a question helps.
- Explaining an incompatibility helps.
- Telling someone else about the project helps.

You do not need to know Java. You do not need to understand Gradle. You do not need to know what a mixin is.

You just need to tell me when something is broken.

## PLEASE DON'T BE INTIMIDATED BY THE CODEBASE

I know the project might look intimidating. There are a lot of files, a lot of systems, and probably a few questionable architectural decisions.

Please don't let that discourage you.

You don't need to understand everything. You don't need to rewrite an entire subsystem to make a meaningful contribution.

Fixing a typo, correcting a calculation, improving a comment, updating documentation, or identifying a bug is valuable.

And if you see something particularly awful, please tell me. I might already know about it. I might not.

Either way, I promise I won't be offended by constructive criticism. I wrote the code. I'm allowed to know it's terrible.

You don't need to be an expert, either. You don't need to have a perfect contribution, a revolutionary feature, or an encyclopedic understanding of the codebase. If you've found something broken, have an idea, or simply want to help, you're welcome here.

I'd much rather have someone reach out with an imperfect contribution than feel intimidated into never contributing at all.

## Fork it. Change it. Make it yours.

If you do fork this project and make something out of it, **please tell me about it!**

Seriously. You can email me personally at **randomcreatefan@gmail.com**. I'd absolutely love to see what you've built. I don't care if it's a tiny modification, a complete rewrite, a fork with a completely different direction, or something that barely resembles Artillery Optics anymore. I want to see it!

Hell, if I like what you've made, there's a very real possibility I'll end up replacing my own mod with your fork in my modpack. How funny would that be? I publish a project, someone takes it, makes it better, and eventually I become a user of their version instead. I'd consider that a pretty fantastic outcome.

And if you'd rather contribute to the original project instead of maintaining a fork, you're more than welcome to open a pull request.

I promise I'll read the diffs. I really do. I might take a while, I might have questions, and I might occasionally need you to explain why you've done something a particular way. That's not me trying to be difficult. I genuinely want to understand what's being added to the project, and I'm not going to pretend I understand something if I don't.

If I don't understand a change, I'll ask. That's it. I'd much rather have a conversation about an implementation than blindly merge something I don't understand.

## I am not your technical support department

Not hostile. Just honest.

You can ask for help, and you'll probably get a response eventually. But don't expect commercial support, guaranteed response times, or immediate hotfixes.

I will read your issue. I will try to understand your problem. I will probably stare at it for a while. I might even fix it.

I cannot promise that I will do any of those things quickly.

## I want to start a club

And if, at any point during your adventures with this project, you find yourself slowly losing your sanity, please feel free to email me.

I want to start a club.

We can exchange stories, compare questionable implementation decisions, discuss bugs that make absolutely no sense, and collectively wonder why we thought installing this mod was a good idea.

Membership requirements are simple:

- Have encountered Artillery Optics.
- Have experienced at least one moment of genuine confusion.
- Be willing to share your suffering.

Previous programming experience is not required. Neither is sanity.

I have absolutely no idea what we'll do once the club exists, but we'll figure that out when we get there.

We do not have T-shirts. We do not have stickers. We do not have a budget for merchandise. We barely have a budget for anything, actually.

Seriously, this entire thing was built with a free Claude account. Do you think I'm rich?

Our official club uniform is whatever you're already wearing.

Our meeting room is the GitHub Issues tab.

Our refreshments are tap water.

Our membership card is a notification saying **"A new issue has been opened."**

And our annual general meeting consists of me opening Claude, pasting an issue, and hoping it doesn't get classified as `general_harm`.

**Artillery Optics: community-supported, financially unsupported.**

---

## A few words about the code, the version number, and the historical crimes

### YES, I KNOW THE CODE IS WEIRD

Some architectural decisions are deliberate. Others are historical. Some are temporary. Some are the result of discovering that Minecraft modding is a strange and occasionally hostile environment.

If you find something that makes you question the sanity of the original developer, congratulations. You have found something that probably made me question my own sanity too.

Please open an issue. I might fix it. I might explain why it exists. I might discover that it shouldn't exist at all.

### PLEASE DO NOT WORSHIP THE VERSION NUMBER

A version number is not a divine guarantee of quality.

And before anyone asks: yes, I know the version history is weird.

The project previously used an internal versioning scheme that eventually produced the magnificent designation:

`0.7.0-devR28`

Or, in its older notation, `VM0m7p0R28`.

I would like to apologise.

The `V` meant version. `M` meant major. `m` meant minor. `p` meant patch. `R` meant revision.

Why did we need all of that? Because apparently three numbers and a development suffix weren't enough.

Revision 28 was not version 0.7.28. It was not a release. It was not a milestone in any conventional sense. It was an internal development revision attached to a project that had grown considerably beyond its original 0.7.0 baseline.

Eventually, we decided to stop pretending this was a sustainable public versioning scheme.

The repository begins at **0.7.1**. The `R28` designation belongs to the project's development history, not its public version number.

From here on, the intended scheme is considerably less deranged:

- `0.7.1`, `0.7.2`, `0.7.3`...
- Then `0.8.0`, followed by `0.8.1`, `0.8.2`...
- And so on.

No more revision numbers masquerading as part of the version. No more alphabet soup. No more archaeological expeditions just to determine what build you're looking at.

I make no promises about the rest of the codebase.

**Please do not worship the version number. It has seen things.**

### THE LEGACY SCRIPTS. OH, THE LEGACY SCRIPTS.

This is not a technical explanation. This is a confession. A historical tragedy. An archaeological warning issued by the person responsible for the archaeological site.

Before this repository, before branches, before commits, before I had the faintest idea of what a proper development workflow was supposed to look like, there was only one thing.

`setup.sh`.

And then another `setup.sh`.

And another.

And another.

You see, Artillery Optics did not originally have a proper version-controlled source tree. There was no convenient way to inspect previous changes, compare revisions, or determine precisely when something broke.

Instead, I distributed the project through self-contained reconstruction scripts.

**THE SOURCE CODE WAS INSIDE THE SHELL SCRIPT.**

Let that sink in for a moment.

Rather than maintaining a repository and distributing changes through Git, I had shell scripts containing the entire project source, which would then reconstruct the project directory when executed.

And somehow, this continued.

It worked.

It kept working.

It was used for development.

It was used to distribute revisions.

It was, for reasons that I am no longer emotionally equipped to investigate, a legitimate part of the development workflow.

The largest surviving example is approximately **898 KB** and contains **16,388 lines**.

Sixteen thousand three hundred and eighty-eight lines.

Of shell script.

For a Minecraft mod.

I want you to understand that this was not some elaborate installer. It wasn't a build system. It wasn't a package manager. It wasn't an especially sophisticated deployment mechanism.

It was a source-code delivery system that had somehow become a shell script with an identity crisis.

The surviving scripts are intended to be preserved as historical artifacts, potentially under `legacy/`.

That directory may not exist in the repository when this document is first published. The scripts may not have been migrated into the public repository yet, either. If you cannot find them, that does not mean they never existed; it may simply mean the archival work is still pending.

They're worth preserving because deleting them would mean throwing away some of the few surviving records of how this project developed before Git.

Some of them contain revisions that would otherwise be lost. Some document intermediate states. Some are the only surviving evidence that certain things ever existed.

And some of them make me question whether I should have been allowed near a terminal unsupervised.

**I AM NOT PROUD OF THE SCRIPTS. I AM PROUD THAT THEY EXIST.**

There is a difference.

The project has since moved to a proper Git repository. We have commits. We have branches. We have actual source files. We can inspect changes without performing digital archaeology on a 900 KB shell script.

We have progressed as a species.

But the scripts remain.

Preserved.

Archived.

Unforgotten.

And hopefully, never executed again.

**A REQUEST TO ANYONE WHO FINDS ONE:**

Please don't judge the entire project by these scripts.

Please don't use them as examples of how the project should be structured.

Please don't assume that the current build process resembles them.

And if you find something that looks particularly questionable, please open an issue.

I will read it.

I will investigate it.

I will probably experience something resembling grief.

**THE SCRIPTS ARE SAFE. THAT'S NOT THE PROBLEM. THE PROBLEM IS THAT THEY WORK LIKE THAT.**

And one final thing.

If you happen to possess an old copy of Artillery Optics, an old reconstruction script, or some forgotten development snapshot that isn't represented in this repository, I would genuinely appreciate hearing about it.

The earliest surviving source snapshot currently recovered is `0.6.1-dev`. There are references to an even older `0.2.0-dev` archive, but its continued existence is unconfirmed.

There may be missing chapters of this project's history.

There may be entire revisions that nobody has seen in years.

Somewhere, perhaps, an ancient `setup.sh` still exists.

Alone.

On an old hard drive.

In a forgotten Downloads folder.

Waiting to be discovered.

**WE WILL FIND YOU, YOU BASTARD.**

*Requiescat in codice.*

### A confession, and an apology

I knew Git existed.

That is perhaps the most embarrassing part of this entire story.

I was not unaware of version control. I had heard of it. I knew what it was for. I knew that people used it to track changes, preserve history, manage revisions, and generally avoid the sort of situation I am about to describe.

I simply didn't think I needed it.

I was naive.

I thought I could manage the project myself. I thought I could keep track of changes, preserve old versions, and maintain a reasonably understandable development history without introducing an actual version control system.

And for a while, I did.

Until the reconstruction scripts happened.

And then they multiplied.

And then they became the development workflow.

And then, somehow, I ended up with approximately 898 KB and 16,388 lines of shell script containing the source code of a Minecraft mod.

I knew Git existed.

**I JUST DIDN'T THINK I NEEDED IT.**

For that, I atone.

I am so, so sorry.

To everyone who opens these files: I am sorry.

To everyone who searches through them: I am sorry.

To everyone who tries to understand the historical development process from these artifacts: I am especially sorry.

To Git, which was available to me all along, I offer my sincerest apologies.

You were right.

I was wrong.

I have seen the light.

I have initialized the repository.

I have committed my sins.

And I shall never again willingly maintain a Minecraft mod through sixteen thousand lines of self-extracting shell script.

**I AM SO SORRY.**

If the historical scripts have been added to the repository, they should be kept in an archival location such as `legacy/`. If that directory or the scripts themselves are absent, they may simply not have been migrated yet. In either case, they are part of the project's history, not recommended tooling, and their preservation should not be interpreted as an endorsement of the methods used to create them.

Please forgive me.

Or don't.

Honestly, that's fair too.

I am sorry that you had to see this.

I am sorry that your editor had to load this.

I am sorry that your search function had to process this.

I am sorry to every shell interpreter that has ever been asked to participate in this historical incident.

I am sorry to the people who wrote proper build systems. I am sorry to the people who maintain sane repositories. I am sorry to anyone who has ever opened `setup.sh` expecting a normal setup script.

**IT IS NOT A NORMAL SETUP SCRIPT.**

I cannot undo what happened. I cannot go back in time and introduce Git to my past self. I cannot make those 16,388 lines disappear without also destroying part of the project's surviving history.

All I can do is preserve them in an appropriately labelled archival location when they're ready to be added to the repository, and ask you to forgive me.

I am not asking you to understand them.

I am not asking you to appreciate them.

I am not even asking you to open them.

I am simply asking you to understand that I have changed.

**I AM SO SORRY.**

And to anyone who actually reads all 16,388 lines:

Please seek help.

You deserve better.

We all deserved better.

*Requiescat in codice.*

### A note on the new `setup.sh`

I would also like to clarify that the intended new `setup.sh` is a completely different affair.

It is supposed to be a sane, relatively ordinary way to obtain the project and build the mod. It will not contain the entire source tree. It will not attempt to reconstruct sixteen thousand lines of Java through the dark arts. It will not require an archaeological expedition.

It should use the actual Git repository and the project's Gradle build system.

**I HAVE LEARNED FROM MY MISTAKES.**

I have embraced version control. I have accepted modern development practices. I have seen the light.

The new `setup.sh` is intended to be a perfectly reasonable way to compile Artillery Optics.

I promise.

...

Probably.

Look, I said I had learned from my mistakes. I didn't say I had become a responsible adult.

### One small problem...

If you're reading this and `setup.sh` doesn't exist, it's probably because I haven't written it yet.

I'm sorry. Again.

The intention is fairly simple:

- Check whether the required dependency JARs are present in `libs/`.
- Check whether a compatible Java environment is available.
- Run the Gradle build.
- Tell you where the resulting JAR ended up.

That's it. No source reconstruction. No 16,388-line shell abomination. No ancient rituals.

Ideally, it should finish with something along the lines of:

```text
Build successful!

Your Artillery Optics JAR should be somewhere around:
build/libs/

Have fun. Please make backups.
```

If you feel like implementing this yourself, I'd genuinely appreciate it. It's not particularly complicated, and a contribution like that would be more than welcome.

Just please don't make it 16,388 lines.

**I AM BEGGING YOU.**

One technical clarification: the script should check for Java 17 compatibility, but Gradle itself may run under Java 21. The important part is that the mod is compiled for Java 17, not that the Gradle process must run on Java 17.

---

## A note to my future self

If you're reading this months or years after writing it, I hope the project is still alive.

I hope someone has contributed something. I hope the issue tracker has actual discussions in it. I hope the code is better than it was when this file was written.

I hope someone opened a pull request.

I hope the issues are being answered.

I hope the documentation is less embarrassing.

And for the love of everything, please update the version number.

Seriously. Update the documentation.

## YOU ACTUALLY READ ALL OF THIS?

Wait.

You read all of this?

The entire thing?

I don't know what to tell you. Thank you, I suppose.

I genuinely didn't expect anyone to get this far. I barely expected myself to read it again after writing it.

If you're here because you're interested in the project, welcome. If you're here because something broke, I'm sorry. If you're here because you want to contribute, please do.

And if you're here because you accidentally opened this file and are now wondering what kind of person writes this much about a Minecraft mod at three in the morning...

Honestly, same.

If you've read this entire document, I genuinely don't know what to say. You could have been doing literally anything else. You could have been playing Minecraft. You could have been sleeping. You could have been reading something written by someone who knows what they're doing.

Instead, you read this.

Thank you. Seriously.

This document is not a contract, a support agreement, a promise, a manifesto, or a particularly good use of anyone's time.

It is a collection of thoughts from the person who made this project, written because apparently the README wasn't long enough.

If you disagree with something here, that's fine. If you find it ridiculous, that's probably intentional.

If you made it this far, please drink some water.

I have absolutely no idea how many people will ever read this, let alone contribute. Maybe nobody will. Maybe this repository will remain a gloriously overengineered Minecraft mod maintained by one sleep-deprived person and an AI that occasionally needs to be reminded what a `HashMap` is.

But someone might stumble across it.

Someone might find a bug, get curious, read the source, and think:

*"I could fix that."*

And then you get a pull request.

Maybe it's one line. Maybe it's an entire subsystem. Maybe it's someone who has never contributed to an open-source project before and is absolutely terrified of submitting their first PR.

And they'll find that the maintainer actually reads their diffs, answers questions, and treats their contribution seriously.

I think that's worth leaving the door open for.

You don't need a community to make a project worth sharing. But you do need to give a community somewhere to start.

And who knows? Maybe one day I'll be reviewing a PR at 3 AM, wondering how the hell someone else's code ended up being better than mine.

The circle of life.

This project exists because I wanted to make something and share it. That's really all there is to it.

I hope people enjoy it. I hope people learn something from it. I hope someone makes something better out of it.

And I hope that, if someone decides to distribute it, they'll do so because they want to share it too, rather than because they've found a way to make a quick buck from someone else's freely available work.

Future me, you really read all this again? Damn.

I'm going to bed.

Please don't make me regret putting it out there.
