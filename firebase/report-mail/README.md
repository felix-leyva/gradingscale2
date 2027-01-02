# Email when shared content needs a look

**State: switched on for the production database since 2027-01-02.** The development database has no triggers: their
names are the same for both databases. What the owner does with an email is in `../review/README.md`.

A report, or a share made without an account, causes an event of the database. Eventarc brings it to the small service in
this folder, which prints one fixed line to its log. An alert of Cloud Monitoring watches for that line and sends an
email: at most one every two hours. The email says which scripts of `../review/` to run.

**Every step below that changes the project needs the owner's yes for that step.** The commands are for bash, in
`firebase/`, with the Google Cloud command line and its beta part (`gcloud components install beta`). This repository is
public: put the values into your shell only, never into a file here, a commit or a pull request.

## What personal data goes where

- The line of the service is always the same: `{"signal":"shared-content-to-review"}`. Alert and email hold nothing else
  about the event.
- Cloud Run also writes a log entry for each request: method, address, status, size, program and IP address. By its
  documentation it has neither the body nor the headers of an event. The headers do hold the id of the share and the uid
  of who reported, so the trial looks at the real entries.
- The event itself (text of the report, uid) passes through Google's Pub/Sub and the memory of the service. Google keeps
  an event which could not be delivered for up to 24 hours.
- Data Access audit logs of the database would hold more. They are off unless somebody enables them; no step here does.

## 1. Accounts and roles

    export PROJECT='<id of the project>' REGION='<region of the database>' EMAIL='<who is told>'
    export NUMBER="$(gcloud projects describe "$PROJECT" --format='value(projectNumber)')"
    export RUNS="report-mail@$PROJECT.iam.gserviceaccount.com" \
      BRINGS="report-mail-trigger@$PROJECT.iam.gserviceaccount.com" BUILDS="report-mail-build@$PROJECT.iam.gserviceaccount.com"

    gcloud services enable --project="$PROJECT" firebasedatabase.googleapis.com run.googleapis.com \
      eventarc.googleapis.com eventarcpublishing.googleapis.com pubsub.googleapis.com cloudbuild.googleapis.com \
      artifactregistry.googleapis.com logging.googleapis.com monitoring.googleapis.com

Three accounts, so that the default one of Compute Engine gets nothing. The one the service runs as has **no role at
all**: the service calls nobody.

    gcloud iam service-accounts create report-mail --project="$PROJECT" --display-name='Report mail, service'
    gcloud iam service-accounts create report-mail-trigger --project="$PROJECT" --display-name='Report mail, triggers'
    gcloud iam service-accounts create report-mail-build --project="$PROJECT" --display-name='Report mail, build'
    gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$BRINGS" \
      --role=roles/eventarc.eventReceiver --condition=None
    gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$BUILDS" \
      --role=roles/run.builder --condition=None

Only in a project where Pub/Sub was enabled on or before 8 April 2021, Pub/Sub also needs the right to sign in as the
account of the triggers:

    gcloud iam service-accounts add-iam-policy-binding "$BRINGS" --project="$PROJECT" \
      --member="serviceAccount:service-${NUMBER}@gcp-sa-pubsub.iam.gserviceaccount.com" --role=roles/iam.serviceAccountTokenCreator

Where that account of Pub/Sub does not exist, the command fails, and the events arrive without it.

## 2. The service

    gcloud run deploy report-mail --project="$PROJECT" --region="$REGION" --source=report-mail \
      --base-image=nodejs26 --automatic-updates \
      --build-service-account="projects/$PROJECT/serviceAccounts/$BUILDS" --service-account="$RUNS" \
      --no-allow-unauthenticated --ingress=internal --max-instances=1 --concurrency=80 \
      --cpu=1 --memory=128Mi --execution-environment=gen1
    gcloud run services add-iam-policy-binding report-mail --project="$PROJECT" --region="$REGION" \
      --member="serviceAccount:$BRINGS" --role=roles/run.invoker

- A new role can take some minutes to work: if the build or a trigger is refused, wait and run the command again.
- 128 MiB need `gen1`.

## 3. The triggers

**First for the development database**, whose name ends in `-test` or `-dev`. `triggers.txt` holds the name, the event
and the path of each. They are in the region of the database.

    export INSTANCE='<name of the database, without its address>'
    echo "$INSTANCE"

Go on only if the printed name ends in `-test` or `-dev`. (In step 6, for production: only if it does **not**.)

    while read -r name event ref <&3; do
      gcloud eventarc triggers create "$name" --project="$PROJECT" --location="$REGION" \
        --event-filters="type=$event" --event-filters="instance=$INSTANCE" --event-filters-path-pattern="ref=$ref" \
        --destination-run-service=report-mail --service-account="$BRINGS" || { echo "STOPPED at $name"; break; }
    done 3< report-mail/triggers.txt

Then compare what is there with the file. Only `same` is good; a line with `<` is missing, one with `>` is too much:

    gcloud eventarc triggers list --project="$PROJECT" --location="$REGION" --format=json | node -e '
      const filter = (trigger, name) => trigger.eventFilters.find(({ attribute }) => attribute === name)?.value;
      const ours = JSON.parse(require("fs").readFileSync(0)).filter(({ destination }) => destination.cloudRun?.service === "report-mail");
      for (const t of ours) console.log(t.name.split("/").pop(), filter(t, "type"), filter(t, "ref"), filter(t, "instance"));
    ' | sort | diff <(sed "s/\$/ $INSTANCE/" report-mail/triggers.txt | sort) - && echo same

After an error in the loop, delete the triggers that exist (step 6) and run it again. New triggers can take two minutes
to work.

## 4. The email

    export CHANNEL="$(gcloud beta monitoring channels create --project="$PROJECT" --display-name='Report mail' \
      --type=email --channel-labels="email_address=$EMAIL" --format='value(name)')"
    gcloud beta monitoring channels describe "$CHANNEL" --project="$PROJECT" --format='value(verificationStatus)'
    export POLICY="$(gcloud monitoring policies create --project="$PROJECT" --policy-from-file=report-mail/alert.json \
      --notification-channels="$CHANNEL" --format='value(name)')"
    gcloud monitoring policies describe "$POLICY" --project="$PROJECT" --format='value(notificationChannels)'

With `UNVERIFIED` the channel does not work. Nothing or `VERIFIED` is fine; the proof is the email of the trial. The last
command has to print the channel. The emails come from `alerting-noreply@google.com`, and their subject begins with
`[ALERT - No severity]`.

**A new or changed alert needs some minutes before it watches.** Wait at least ten minutes before the trial: lines written
23 to 80 seconds after the policy was created opened no alert. Google documents no figure.

## 5. Trial, in the development database

Nothing else tests the filters of Eventarc, the roles and the alert. Have the log open in a second shell with the same
variables; this command prints every signal of the last ten minutes, and how many there are (a start of the service
also logs lines of `npm`, which the filter leaves out):

    gcloud logging read 'resource.type="cloud_run_revision" AND resource.labels.service_name="report-mail" AND log_id("run.googleapis.com/stdout") AND jsonPayload.signal="shared-content-to-review"' \
      --project="$PROJECT" --freshness=10m --format='value(timestamp,jsonPayload.signal)' | nl

1. Open the development database in the Firebase console, and check its name. Make these five writes **one at a time. After
   each, wait until the log has at least one new line**, and only then make the next:

   | | Path | Value | Trigger |
   |---|---|---|---|
   | 1 | `shared/v1/reports/trial/trial` | 1 | `report-created` |
   | 2 | the same | 2 | `report-updated` |
   | 3 | `shared/v1/personReports/trial/trial` | 1 | `person-report-created` |
   | 4 | the same | 2 | `person-report-updated` |
   | 5 | `shared/v1/pending/trial` | 1 | `pending-created` |

   All lines are the same and Google may deliver one event twice, so counting five at the end could hide a dead trigger.
   Normally there are five in the end.
2. **One** email arrives. Look in the spam folder too, and mark it there as no spam. Without an email, look in Cloud
   Monitoring, under Alerting, whether an alert was opened at all.
3. Delete the three entries. After five minutes there is no new line.
4. Wait until **more than two hours** have passed since the email. Write entry 5 again: a second email arrives. Delete the
   entry. This shows that an earlier incident does not silence later emails. Somebody
   [reported](https://www.googlecloudcommunity.com/gc/Google-Cloud-s-Observability/Log-based-alerts-does-not-trigger-with-high-values-for/m-p/451964)
   an alert which never fired with a longer time between emails, so the exact values of `alert.json` have to pass here.
5. Look at **all** log entries of the service. None may hold `trial`, which stands for the id of a share and a uid:

       gcloud logging read 'resource.type="cloud_run_revision" AND resource.labels.service_name="report-mail"' \
         --project="$PROJECT" --freshness=1d --format=json > /tmp/report-mail-log.json
       grep -c trial /tmp/report-mail-log.json
       grep -c shared-content-to-review /tmp/report-mail-log.json
       grep -c 'run.googleapis.com%2Frequests' /tmp/report-mail-log.json

   The first number has to be 0, and the **other two more than 0**. If one of those two is 0, the log was not read
   completely and the first number proves nothing: repeat the download. If `trial` is found, stop here: go no further,
   and tell the owner what is stored. Delete the file.

## 6. Production

The names of the triggers are the same for both databases, so the ones for development go first:

    while read -r name event ref <&3; do
      gcloud eventarc triggers delete "$name" --project="$PROJECT" --location="$REGION" --quiet
    done 3< report-mail/triggers.txt

Set `INSTANCE` to the production database, run `echo "$INSTANCE"` and confirm that the name does **not** end in `-test`
or `-dev`. Then repeat the loop of step 3, with the comparison. After that, repeat the writes of step 5 there,
again one at a time with a new line after each, and delete them: no new line. The email needs no second check, but one
may arrive.

## 7. Afterwards

`../review/README.md` says what the owner does when an email arrives, and how often to look without one.

**To repeat the trial later**, move the triggers to the development database (the loop of step 6, then step 3) and back.
Until they are in production again, what arrives there sends no email: run `node review.mjs list --env production` a few
minutes after they are back.

## Muchos correos

Many emails: at most twelve in 24 hours. Google sends 20 a day at most for one alert and is silent afterwards, which is
why `alert.json` has two hours and never less.

- **Many shares without an account wait.** `config/sharing/anonymousEnabled` = `false` in the database stops sharing
  without an account **for everybody**. It changes production: only with the owner's yes, and switch it on again
  afterwards. A ban helps little, because a new anonymous session has a new uid.
- **Many reports.** No switch in the rules stops them, and a ban does not either: it stops publishing only. Dismiss the
  false ones and snooze the alert (GNU `date`; on macOS `-v+1d` instead of `-d '+1 day'`):

      gcloud monitoring policies list --project="$PROJECT" --filter='displayName="Shared content to review"' --format='value(name)'
      gcloud monitoring snoozes create --project="$PROJECT" --display-name='Many reports' \
        --criteria-policies='<name of the policy>' \
        --start-time="$(date -u +%Y-%m-%dT%H:%M:%SZ)" --end-time="$(date -u -d '+1 day' +%Y-%m-%dT%H:%M:%SZ)"

- **After every snooze run `node review.mjs list --env production`**: what arrived meanwhile sends no email later.

## What stays silent

- A deleted trigger, a lost role, a channel that no longer works, an email in the spam folder.
- A share made by a hand-written request without its entry in `pending`: only `list` shows it (`unlisted`). A trigger on
  all shares would send an email for every share with an account.
- What arrives within two hours after an email: it is in `list`, so look only once the two hours are over.

Hence the trial, also after **every** change here, of the triggers or of these paths in `../database.rules.json`.

## Cost and care

- At worst about 0.35 US dollars a month for the alert, which Google does not charge before September 2027. Service,
  events and logs stay within what is free, unless somebody floods them.
- **Before 30 April 2029 deploy with a newer `--base-image`**, then the trial again. Node 26 ends there, and from
  31 October 2029 the service cannot be deployed and may be switched off. Google tells the project's owners 90 days before.
- Events of the database are a preview at Google. The service reads nothing of their format.

## Remove it

Delete the triggers as in step 6. In a new shell set the variables of step 1 again, and `POLICY` and `CHANNEL` from
`gcloud monitoring policies list` and `gcloud beta monitoring channels list`. Then:

    gcloud monitoring policies delete "$POLICY" --project="$PROJECT"
    gcloud beta monitoring channels delete "$CHANNEL" --project="$PROJECT"
    gcloud run services delete report-mail --project="$PROJECT" --region="$REGION"
    gcloud projects remove-iam-policy-binding "$PROJECT" --member="serviceAccount:$BRINGS" --role=roles/eventarc.eventReceiver --condition=None
    gcloud projects remove-iam-policy-binding "$PROJECT" --member="serviceAccount:$BUILDS" --role=roles/run.builder --condition=None
    for account in "$RUNS" "$BRINGS" "$BUILDS"; do gcloud iam service-accounts delete "$account" --project="$PROJECT"; done

The container image in Artifact Registry (repository `cloud-run-source-deploy`) and the uploaded source in Cloud Storage
stay behind and can be deleted.

First give `../review/README.md` a routine again which does not rely on the email.
