{{/* Resource name: the release name, or "<release>-iam-svc-dir" if the release name doesn't contain it. */}}
{{- define "iam-svc-dir.fullname" -}}
{{- if contains .Chart.Name .Release.Name }}
{{- .Release.Name | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- printf "%s-%s" .Release.Name .Chart.Name | trunc 63 | trimSuffix "-" }}
{{- end }}
{{- end }}

{{- define "iam-svc-dir.selectorLabels" -}}
app.kubernetes.io/name: {{ .Chart.Name }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{- define "iam-svc-dir.labels" -}}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version }}
{{ include "iam-svc-dir.selectorLabels" . }}
app.kubernetes.io/version: {{ include "iam-svc-dir.imageTag" . | quote }}
app.kubernetes.io/part-of: iam
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- end }}

{{- define "iam-svc-dir.imageTag" -}}
{{- default .Chart.AppVersion .Values.image.tag }}
{{- end }}

{{/* Dev Postgres (postgres.enabled). Its own name label keeps it out of the app Service's selector. */}}
{{- define "iam-svc-dir.postgresName" -}}
{{- printf "%s-postgres" (include "iam-svc-dir.fullname" .) | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "iam-svc-dir.postgresSelectorLabels" -}}
app.kubernetes.io/name: {{ .Chart.Name }}-postgres
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end }}

{{/* JDBC URL: the in-chart Postgres when postgres.enabled, otherwise database.url (e.g. a managed service). */}}
{{- define "iam-svc-dir.databaseUrl" -}}
{{- if .Values.postgres.enabled }}
{{- printf "jdbc:postgresql://%s:5432/directory" (include "iam-svc-dir.postgresName" .) }}
{{- else }}
{{- required "database.url is required when postgres.enabled is false" .Values.database.url }}
{{- end }}
{{- end }}

{{/* Name of the Secret holding the DB password and service key, after validating the values. */}}
{{- define "iam-svc-dir.secretName" -}}
{{- if .Values.secrets.existingSecret }}
{{- .Values.secrets.existingSecret }}
{{- else }}
{{- if not .Values.secrets.idpToDirectoryKey }}
{{- fail "Set secrets.existingSecret, or secrets.idpToDirectoryKey and secrets.dbPassword (generate the key with: openssl rand -base64 32)" }}
{{- end }}
{{- if lt (len .Values.secrets.idpToDirectoryKey) 32 }}
{{- fail "secrets.idpToDirectoryKey must be at least 32 characters (generate one with: openssl rand -base64 32)" }}
{{- end }}
{{- include "iam-svc-dir.fullname" . }}
{{- end }}
{{- end }}
