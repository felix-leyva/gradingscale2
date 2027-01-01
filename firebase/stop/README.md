# Stop switch for a database

A disabled database refuses every read and write and keeps its data. The app works offline meanwhile and syncs later.

- **By hand**: `../review/switch.mjs` switches one database off and on (`../review/README.md`, "Switch a database off and on").
- **Automatic**: the function in this folder. Cloud Monitoring sees far more download traffic than normal, tells a Pub/Sub
  topic, and the function disables that database. It never switches one on, and never the default database, which serves
  the released old app.

**Every step below that changes the project needs the owner's yes for that step.** The commands are for bash, in
`firebase/`, with the Google Cloud command line and its beta part (`gcloud components install beta`). This repository is
public: put the values into your shell only, never into a file here, a commit or a pull request.

## Set up

    export PROJECT='<id of the project>' REGION='<region of the database>' EMAIL='<who is told>'
    export NUMBER="$(gcloud projects describe "$PROJECT" --format='value(projectNumber)')"
    export TOPIC=stop-database ACCOUNT="stop-database@$PROJECT.iam.gserviceaccount.com"
    # Full names, separated by commas: the "Instance" line of `node switch.mjs status`. Never the default database.
    export STOP_INSTANCES='projects/<number>/locations/<region>/instances/<name>'

APIs, topic, and an account of its own (never the default one of Compute Engine) whose role can only look and disable:

    gcloud services enable --project="$PROJECT" firebasedatabase.googleapis.com cloudfunctions.googleapis.com \
      run.googleapis.com eventarc.googleapis.com pubsub.googleapis.com cloudbuild.googleapis.com \
      artifactregistry.googleapis.com monitoring.googleapis.com
    gcloud pubsub topics create "$TOPIC" --project="$PROJECT"
    gcloud iam service-accounts create stop-database --project="$PROJECT" --display-name='Stop switch'
    gcloud iam roles create stopDatabase --project="$PROJECT" --title='Stop switch' --stage=GA \
      --permissions=firebasedatabase.instances.get,firebasedatabase.instances.disable
    gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$ACCOUNT" \
      --role="projects/$PROJECT/roles/stopDatabase" --condition=None

The function, and the right to call it. `^;^` changes the separator, because the value has commas:

    gcloud functions deploy stop-database --project="$PROJECT" --region="$REGION" --gen2 --runtime=nodejs22 \
      --source=stop --entry-point=stopDatabase --trigger-topic="$TOPIC" --retry --max-instances=1 \
      --run-service-account="$ACCOUNT" --trigger-service-account="$ACCOUNT" --no-allow-unauthenticated \
      --set-env-vars="^;^STOP_INSTANCES=$STOP_INSTANCES"
    gcloud run services add-iam-policy-binding stop-database --project="$PROJECT" --region="$REGION" \
      --member="serviceAccount:$ACCOUNT" --role=roles/run.invoker

In a project from before April 2021, Pub/Sub also needs the right to sign in as that account:

    gcloud iam service-accounts add-iam-policy-binding "$ACCOUNT" --project="$PROJECT" \
      --member="serviceAccount:service-$NUMBER@gcp-sa-pubsub.iam.gserviceaccount.com" --role=roles/iam.serviceAccountTokenCreator

Try the way from the topic to the function. The log has to say `ignored`, `not a message of version 1.2`. An error about
`STOP_INSTANCES` means that the list is wrong, and then nothing would ever be stopped; Pub/Sub repeats the message until
the list is right.

    gcloud pubsub topics publish "$TOPIC" --project="$PROJECT" --message='{}'
    gcloud functions logs read stop-database --project="$PROJECT" --region="$REGION" --gen2 --limit=10

The two channels. The account that publishes to the topic exists only after the first channel does:

    export PUBSUB_CHANNEL="$(gcloud beta monitoring channels create --project="$PROJECT" --display-name='Stop switch' \
      --type=pubsub --channel-labels="topic=projects/$PROJECT/topics/$TOPIC" --format='value(name)')"
    export EMAIL_CHANNEL="$(gcloud beta monitoring channels create --project="$PROJECT" --display-name='Stop switch, email' \
      --type=email --channel-labels="email_address=$EMAIL" --format='value(name)')"
    gcloud pubsub topics add-iam-policy-binding "$TOPIC" --project="$PROJECT" --role=roles/pubsub.publisher \
      --member="serviceAccount:service-$NUMBER@gcp-sa-monitoring-notification.iam.gserviceaccount.com"

## The alert

The owner names the two numbers. Look at the download figures of the last 30 days first: a normal day must not stop
sync.

    export WINDOW='<seconds>s' BYTES='<bytes sent within the window>'
    # The databases of STOP_INSTANCES, by name only, each as \"name\", separated by commas:
    export NAMES='\"<name>\"'
    policy="$(mktemp)"
    cat > "$policy" <<JSON
    {
      "displayName": "Stop switch: database traffic",
      "userLabels": { "stop_switch": "database" },
      "combiner": "OR",
      "conditions": [{
        "displayName": "Bytes sent by one database",
        "conditionThreshold": {
          "filter": "metric.type = \"firebasedatabase.googleapis.com/network/sent_bytes_count\" AND resource.type = \"firebase_namespace\" AND resource.label.table_name = one_of($NAMES)",
          "aggregations": [{ "alignmentPeriod": "$WINDOW", "perSeriesAligner": "ALIGN_SUM" }],
          "comparison": "COMPARISON_GT",
          "thresholdValue": $BYTES,
          "duration": "60s",
          "evaluationMissingData": "EVALUATION_MISSING_DATA_INACTIVE"
        }
      }],
      "alertStrategy": {
        "autoClose": "1800s",
        "notificationChannelStrategy": [{ "notificationChannelNames": ["$PUBSUB_CHANNEL"], "renotifyInterval": "1800s" }]
      },
      "notificationChannels": ["$PUBSUB_CHANNEL", "$EMAIL_CHANNEL"]
    }
    JSON
    gcloud monitoring policies create --project="$PROJECT" --policy-from-file="$policy"

If you copy the block, remove the indentation of the last `JSON` line, or the shell does not find the end.

- `stop_switch` marks the policy: the function ignores every other one.
- No reducer across series: each database is a series of its own, and the message names it.
- `duration` is 60 s because with 0 the setting for missing data is ignored.
- `evaluationMissingData` and `autoClose` close the incident of a disabled database, which sends no more data.
- `renotifyInterval` repeats the message to the function while the incident is open. Without it a stop which failed for
  longer than ten minutes would never be tried again.

**The email says that the alert fired, not that the database is off.** Run `node switch.mjs status --env …` in
`review/`, and `off` if it is still `ACTIVE`.

## Switch it on again

1. **Find the cause first**, in the graphs of Monitoring (bytes, connections, requests). The database itself cannot be
   read while it is off, and the scripts in `review/` fail.
2. **The incident has to be closed, or the policy snoozed.** While it is open, a database that you switch on is stopped
   again within 30 minutes. Without a snooze also wait for the window plus the delay of the metric after the stop, or the
   old bytes open a new incident.
3. In `review/`: `node switch.mjs on --env …`, then `status`.

A snooze closes the open incident. It has to last at least the window plus the delay of the metric; **watch the graphs
until the snooze ends**. This one lasts two hours (GNU `date`; on macOS `-v+2H` instead of `-d '+2 hours'`):

    gcloud monitoring policies list --project="$PROJECT" --filter='user_labels.stop_switch=database' --format='value(name)'
    gcloud monitoring snoozes create --project="$PROJECT" --display-name='Database switched on again' \
      --criteria-policies='<name of the policy>' \
      --start-time="$(date -u +%Y-%m-%dT%H:%M:%SZ)" --end-time="$(date -u -d '+2 hours' +%Y-%m-%dT%H:%M:%SZ)"

The trial procedure is kept with the owner's private notes.

For another list of databases deploy again with the new `STOP_INSTANCES`; the policy has its own list (`NAMES`).

## Limits

- **The catalogue**: never list a database which builds without accounts read.
- **The role** is granted on the project and only disables and looks: it cannot delete, read data or switch on. The code
  chooses the database, from `STOP_INSTANCES`.
