# Privacy Policy

Cubench (formerly Nano Timer) is a free and open source Android app developed by Nicolas Aubinet. The source code is available on GitHub under the GNU GPL v3.0 license. The app is also available on Google Play.

**In short: if you do not use a smart cube, nothing about you is sent. Smart cube users share their algorithms under a random ID. After 100 eligible solves with a method, they also share the method, step percentages and average solve time. Sharing is on by default and one switch turns it all off. If you use the optional coach, a separate summary of your solve statistics is sent for your weekly practice plan. If you report a wrong reconstruction, you send that one solve.**

# Data on your phone

Your solves, times, smart cube recordings and settings are stored on your device only. They are erased when you clear the app's data or uninstall it. The app has no accounts, and I never see this data.

**Bluetooth and location.** The app uses Bluetooth only to connect to a smart cube. On Android 11 and older, Android requires the location permission for any Bluetooth scan; the app never reads or stores your location.

# Smart cube statistics

**Until a smart cube has been connected, nothing is sent.** Settings → Smart cube → “Share smart cube statistics” controls both algorithm usage and step breakdowns. It is on by default. If you previously turned off “Share which algorithms I use”, both stay off. If you left it on, sharing now includes the step summaries described below.

**Algorithms.** For each OLL, PLL, F2L pair and CMLL case (Roux), Cubench sends the algorithm you used at least twice in the case's five latest one-look solves. The first send carries every eligible case; later sends carry only changes. Algorithm votes contain no times. The random sharing ID used for community statistics is separate from your Coach ID and has no name, email address or Google account attached.

**Step breakdowns.** For each supported method, Cubench sends the method, the percentage of time spent on each compared step, your average solve time and the sample size (100) under the same sharing ID. Each summary covers your latest 100 completed smart cube solves with that method and regular 3×3 scrambles. For example, Roux compares first block, second block, CMLL and LSE. Blindfolded solves compare memorisation, edges and corners. The percentages help show a typical solve in Analysis. The average helps check how the percentages vary with solver speed. No individual times, moves, scrambles, solve dates, blindfolded targets or solve type names are included in these summaries. You can see the comparisons without sharing anything.

**When.** Cubench checks for changes in the background about once a day when online. Each method needs 100 eligible solves for its first summary. Updates require both seven days and 25 new eligible solves with that method. Cubench sends all summaries due together with any algorithm changes.

**Checking the app is genuine.** So that votes cannot be faked in bulk, each send carries a Google Play Integrity token: the app asks Google Play to vouch that it is the real Cubench from Google Play, running on a genuine Android device, and the server has Google check that token. Google Play handles this under Google's own privacy policy. The token says nothing about your solves, and the server does not keep it.

**Who processes it.** The same server as the coach (Google Cloud in Belgium, with its database hosted by Neon in Germany). It is never sent to Anthropic.

**What is kept, and for how long.** Under your sharing ID, the server keeps the algorithm you use for each case and the date the ID was first seen, for as long as sharing stays on. It also keeps a record of each vote it receives for 90 days, so that a batch of fake votes can be removed and the votes it replaced put back. Once a day, it combines everyone's votes into a share per algorithm for each case. A case is published only once 30 users have voted on it, and an algorithm that is not in the app's list only once 5 users turn it. These combined figures name nobody, and they are what the app shows. The app downloads them about once a week, for any smart cube user whether sharing is on or off; that download sends nothing about you, not even the sharing ID. Your IP address is used only to limit how often sends can be made: the server holds it in memory and never stores it, and the hosting provider's request logs keep it for a day. The sharing ID is never written to the server's logs.

**Step averages.** For each method, the server keeps your latest summary and when it arrived. To tell which contributions have changed, it keeps a fingerprint of the percentages last counted for your sharing ID. Each day it checks the average across contributors whose sharing IDs are at least a week old, giving each contributor equal weight. It publishes only the aggregate percentages and contributor count for methods with at least 30 contributors. Updates wait for changes from at least five contributors to that method to make it harder to work out one person’s breakdown by comparing reports. Your average solve time stays private. The app downloads the comparisons with the weekly algorithm figures. Published averages can remain in app versions and cached copies.

**Daily counts.** The server also counts how many users share smart cube statistics, how many are new, how many changed an algorithm and how many votes and changes it received each day. These totals name nobody and are kept.

**Turning it off.** Turning off “Share smart cube statistics” stops both uploads. The app retires the sharing ID and uses it only to request deletion, retrying if offline. If an older server accepts the request, the app requests deletion again just over two days later to catch any delayed uploads. The server keeps a hash of the old ID and the deletion time until the first cleanup after two days to block delayed uploads. Turning sharing back on starts with a new ID. If you uninstall without turning sharing off, your latest contributions remain on the server under that random ID.

**Why (legal basis).** Cubench uses these statistics to show which algorithms cubers use and how they typically divide their solve time across the steps of each method (legitimate interest, article 6(1)(f) of the GDPR). You can exercise your right to object at any time by turning the switch off.

# Reconstruction reports

If a smart cube solve was read wrong, you can tap "Reconstruction wrong?" on it and then Send report. Nothing is sent until you tap Send.

**What is sent.** That one solve: its time, scramble, date and solve type name, its smart cube recording (the moves, their timing and the cube's orientation during the solve), the breakdown as the app showed it, and the name of the cube model. With it go the comment you typed, your email address if you gave one (it is optional, and only used to reply to you), the app version, your phone's model and Android version, and your Coach ID.

**Who processes it, and for how long.** The report goes to the same server as the coach (Google Cloud in Belgium), which emails it to my inbox at nanotimercube@gmail.com (Gmail, Google) and does not keep it. The server keeps only a note of the report: its id, your Coach ID and when it arrived, for two days (database by Neon in Germany), to limit how many reports can be sent in a day. If the phone is offline, the app keeps the report and sends it when it can; one not sent after 14 days is deleted. Your IP address is handled as for the coach, below. Reports are never sent to Anthropic. I use them only to fix how solves are read, including as test cases for the app.

**Why (legal basis).** You choose to send it (your consent, article 6(1)(a) of the GDPR).

# The coach (optional, paid, free while in beta)

The coach reads your solve statistics and writes you a practice plan every week. It runs on a server, which it shares with reconstruction reports and algorithm usage sharing. **Nothing about you is sent unless you subscribe, start the free trial, join the beta, or enter an access code.** When your subscription, the beta or your access ends, sending stops.

**Beta status.** While the beta runs, the app asks the server about once a day whether it still has places, so it can offer it to you. If you have not joined, that request carries nothing about you: no Coach ID, no statistics. Like any request over the internet, it shows the server your IP address, which is handled as described below. Once the beta has ended, the app stops asking.

**When.** Once a week, in the background, when a new plan is due. Also when you open the Analysis screen to refresh your practice sets or daily drill, when the daily recap checks for a drill, and when you send a plan rating.

**Drill activity.** With weekly plans enabled and coach access active, requests for a plan, practice sets or a daily drill also carry totals for this week and last week. For each kind of drill (daily, weekly plan, coach practice or manual), these are the week starting Monday, number of days practiced, sessions and repetitions, plus how many daily drills you finished. I use these figures to see which drills people use and how often. The server groups them under a one-way code computed from your Coach ID and deletes them 30 days after the start of the week. These counts do not go to the AI model. Sending stops when your coach access ends.

**Deleting drill activity.** After a deletion request, the server keeps only the one-way code and a week cutoff for up to 15 days to prevent your phone from restoring the deleted totals. It ignores totals for the affected weeks, including any practice later in the same week. To cover all time zones, the cutoff includes any week that has already started anywhere when the request is processed.

**What is sent.** A summary of one solve type's statistics: average and best times per step and per last layer case, move and pause counts, which algorithms you know, your drill results, and what your last plan asked of you and what you have done since. It does not contain your individual solves, scrambles, dates, or any text you typed, such as the names of your solve types. It carries no name, email address or Google account. With it go random identifiers created by the app (your Coach ID, shown in Settings, Coach), your Google Play purchase token so the subscription can be checked, and the app's language so the plan is written in it.

**Plan ratings.** During the beta, and whenever you turn plan feedback on, you can rate a plan: its stars, whether each focus suits you and why not, whether you worked on last week's plan, and any text you choose to type. Beta members rate each plan before the next one is written. With a rating go a few measures of how the plan was used: which focuses you looked at, how many drill repetitions you did for each, and how long after the plan arrived you rated it. Ratings go to the same server, are never sent to Anthropic, and are read only by me, to improve the coach.

**Plan reports.** You can report a plan from the Plan tab's menu, for example if it says something offensive or gives harmful advice. The report (the reason you picked and any text you typed), the plan it is about, the app version and your Coach ID are emailed to me (Gmail, Google) to review and are not kept on the server, which keeps only a note of the report (its id, which install sent it and when it arrived) for two days, to limit how many can be sent. Reports are never sent to Anthropic. Sending one is your choice (your consent, article 6(1)(a) of the GDPR).

**Who processes it.** The server runs on Google Cloud in Belgium, with its database hosted by Neon in Germany. To write the plan, the summary is sent to Anthropic in the United States, whose AI model, Claude, writes it. Anthropic processes it only on my behalf, does not use it to train its models, and deletes it within 30 days. The transfer to the United States is covered by the European Commission's Standard Contractual Clauses, which are part of Anthropic's data processing terms.

**What is kept, and for how long.** The server keeps each summary and the plan written from it for 30 days, to limit how many plans are written per week, to avoid writing the same plan twice, and so I can check the plans to improve the coach. It also keeps a record of each request made to the AI model, with your Coach ID, for 14 days, to keep its cost in check. If you entered an access code, the server keeps the code with your Coach ID so it knows your access, and deletes both 30 days after your access ends. If the code can still be entered by then, the note that your Coach ID used it is kept until I withdraw the code, so the same code cannot be used twice. Plan ratings are kept for 30 days. If you join the beta, the server keeps your Coach ID, the date you joined, the dates of your first and latest plan and rating, how many plans you received, and when you last opened the Analysis screen, so I can see whether the coach stays useful past its first weeks; it keeps them until the beta's thank-you offer has been given, then deletes them. Your IP address is used to limit how often requests can be made and is deleted within a day; the hosting provider's request logs keep it for a day. The server also writes a short record of each request, kept 14 days to find the cause of a problem: which part of the coach was asked, whether it answered, how long it took and what the plan cost, with a shortened one-way code computed from your Coach ID in place of the ID itself, and never your IP address. To tell whether a case is slow for you or slow for everyone, the server combines all users' latest summaries into one average per case; only those combined averages are kept, so no stored figure can be traced back to you. Before anything is deleted, the server also counts each day's totals: how many plans were written and to how many users, what they cost, how many ratings were sent and their stars, and how often each kind of focus was answered "Yes" or "Not quite" and why. These totals name nobody and are kept.

**Why (legal basis).** Sending the summary, and during the beta the ratings, is needed to provide the coach you subscribed to or the beta you joined (article 6(1)(b) of the GDPR). A rating you send outside the beta is your choice (your consent, article 6(1)(a)).

**Notifications.** The "plan ready" and reminder notifications are created on your phone; nothing is sent to show them. The reminder can be turned off in the settings.

**Subscriptions.** Google Play handles payments. I never see your payment details. To count subscribers and see whether people keep using the coach after the beta, the server keeps what Google Play last reported about your subscription (the product, its status and when the current period ends), and when it first and last checked. It links your Coach ID to a one-way code computed from the purchase token, without storing the token. It deletes this record 60 days after the reported end or the last check, whichever is later. If you request deletion, the server keeps one-way codes for up to two days to stop older checks still waiting to be saved from restoring the record.

**Coach usage totals.** The server counts how many subscribers there are each day and how many received a plan in the previous 30 days. It also groups coach users by the week they joined and counts how many received plans in each of the next three weeks. These totals name nobody and are kept.

# Website visits

The website counts its visits with Cloudflare Web Analytics, to know how many people come, to which pages and from where. It sets no cookies and does not fingerprint you or follow you from site to site. What it sees is the page you opened, the site that sent you there, your browser and type of device, your country, and how fast the page loaded. It is run by Cloudflare (Cloudflare, Inc., United States). This is the website only: the app sends nothing to it.

**Why (legal basis).** Knowing how many people visit, and from where, without identifying anyone (legitimate interest, article 6(1)(f) of the GDPR).

# Other platforms waitlist (website)

The website has a form where you can ask to hear when Cubench comes to another platform (the web, Windows, Mac, Linux or iPhone). This has nothing to do with the app: nothing is collected unless you fill in the form.

**What is collected.** Your email address, the platforms you ticked, and the two optional boxes: whether you would like to test a beta, and whether you have a smart cube. You first get one email asking you to confirm your address; until you confirm, you are not on the list and get nothing else.

**What it is used for.** To email you when Cubench comes to a platform you picked, or earlier with a beta to test if you ticked that box, and to count how many people want each platform, which decides what gets built. It is never used for anything else, and never sold or shared.

**Who processes it.** The list is held by EmailOctopus (Three Hearts Digital Ltd, United Kingdom), which stores it on Amazon Web Services in the European Union and sends the emails.

**How long, and how to leave.** Until you unsubscribe: every email has a one-click unsubscribe link, or you can email me and I will delete your entry.

**Why (legal basis).** You choose to sign up (your consent, article 6(1)(a) of the GDPR), and you can withdraw it at any time by unsubscribing.

# Your rights

You can ask for a copy of the data the server holds about you, or for its deletion, by emailing me your Coach ID (Settings, Coach). Coach summaries, plans and plan ratings are deleted after 30 days in any case. For community statistics the sharing ID is shown nowhere, so I cannot tell which votes or step summaries are yours; turning sharing off deletes them. You can also file a complaint with your data protection authority.

# Contact

If you have any questions about this privacy policy, you can contact me by email: contact@cubench.app

Last updated: December 29, 2026
