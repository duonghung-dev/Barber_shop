--
-- PostgreSQL database dump
--

\restrict 6ww4aEHIYVLV2ayrwZivXnFe3Cn2aY0c0OMnj9oXGrvCCXdhf0AGWsYsyGSEAdq

-- Dumped from database version 18.4
-- Dumped by pg_dump version 18.4

-- Started on 2026-11-30 09:04:28

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- TOC entry 2 (class 3079 OID 16385)
-- Name: btree_gist; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS btree_gist WITH SCHEMA public;


--
-- TOC entry 5632 (class 0 OID 0)
-- Dependencies: 2
-- Name: EXTENSION btree_gist; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION btree_gist IS 'support for indexing common datatypes in GiST';


SET default_table_access_method = heap;

--
-- TOC entry 241 (class 1259 OID 17739)
-- Name: audit_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_logs (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    actor_user_id uuid,
    action character varying(80) NOT NULL,
    entity_type character varying(80) NOT NULL,
    entity_id uuid,
    before_data jsonb,
    after_data jsonb,
    request_id character varying(100),
    ip_address inet,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- TOC entry 239 (class 1259 OID 17676)
-- Name: barber_branch_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.barber_branch_history (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    barber_id uuid NOT NULL,
    old_branch_id uuid,
    new_branch_id uuid NOT NULL,
    changed_by_user_id uuid,
    reason text,
    changed_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_barber_branch_history_different CHECK ((old_branch_id IS DISTINCT FROM new_branch_id))
);


--
-- TOC entry 226 (class 1259 OID 17279)
-- Name: barber_services; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.barber_services (
    barber_id uuid NOT NULL,
    service_id uuid NOT NULL,
    assigned_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- TOC entry 230 (class 1259 OID 17347)
-- Name: barber_time_off; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.barber_time_off (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    barber_id uuid NOT NULL,
    start_at timestamp with time zone NOT NULL,
    end_at timestamp with time zone NOT NULL,
    reason text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_barber_time_off_time CHECK ((start_at < end_at))
);


--
-- TOC entry 227 (class 1259 OID 17299)
-- Name: barber_weekly_schedules; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.barber_weekly_schedules (
    barber_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- TOC entry 228 (class 1259 OID 17314)
-- Name: barber_working_days; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.barber_working_days (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    barber_id uuid NOT NULL,
    day_of_week smallint NOT NULL,
    CONSTRAINT chk_barber_working_days_day CHECK (((day_of_week >= 1) AND (day_of_week <= 7)))
);


--
-- TOC entry 229 (class 1259 OID 17331)
-- Name: barber_working_shifts; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.barber_working_shifts (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    working_day_id uuid NOT NULL,
    start_time time without time zone NOT NULL,
    end_time time without time zone NOT NULL,
    CONSTRAINT chk_barber_working_shifts_time CHECK ((start_time < end_time))
);


--
-- TOC entry 225 (class 1259 OID 17245)
-- Name: barbers; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.barbers (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid,
    branch_id uuid NOT NULL,
    name character varying(100) NOT NULL,
    bio character varying(1000),
    experience_years smallint DEFAULT 0 NOT NULL,
    image_url character varying(2048),
    status character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_barbers_experience CHECK (((experience_years >= 0) AND (experience_years <= 60))),
    CONSTRAINT chk_barbers_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);


--
-- TOC entry 238 (class 1259 OID 17651)
-- Name: booking_status_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.booking_status_history (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    booking_id uuid NOT NULL,
    old_status character varying(20),
    new_status character varying(20) NOT NULL,
    changed_by_user_id uuid,
    change_reason text,
    changed_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_booking_status_history_new_status CHECK (((new_status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'IN_PROGRESS'::character varying, 'COMPLETED'::character varying, 'CANCELLED'::character varying])::text[])))
);


--
-- TOC entry 232 (class 1259 OID 17396)
-- Name: bookings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.bookings (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    customer_id uuid NOT NULL,
    barber_id uuid NOT NULL,
    branch_id uuid NOT NULL,
    service_id uuid NOT NULL,
    start_at timestamp with time zone NOT NULL,
    end_at timestamp with time zone NOT NULL,
    note text,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    original_price bigint NOT NULL,
    promotion_id uuid,
    promotion_name character varying(100),
    promotion_type character varying(24),
    discount_percent smallint DEFAULT 0 NOT NULL,
    discount_amount bigint DEFAULT 0 NOT NULL,
    final_price bigint NOT NULL,
    cancellation_reason text,
    cancelled_by_user_id uuid,
    cancelled_by_role character varying(16),
    cancelled_at timestamp with time zone,
    confirmed_at timestamp with time zone,
    started_at timestamp with time zone,
    completed_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_bookings_cancelled_role CHECK (((cancelled_by_role IS NULL) OR ((cancelled_by_role)::text = ANY ((ARRAY['CUSTOMER'::character varying, 'ADMIN'::character varying])::text[])))),
    CONSTRAINT chk_bookings_discount_amount CHECK ((discount_amount >= 0)),
    CONSTRAINT chk_bookings_discount_percent CHECK (((discount_percent >= 0) AND (discount_percent <= 100))),
    CONSTRAINT chk_bookings_final_price CHECK ((final_price >= 0)),
    CONSTRAINT chk_bookings_original_price CHECK ((original_price >= 0)),
    CONSTRAINT chk_bookings_price_calculation CHECK (((final_price = (original_price - discount_amount)) AND (discount_amount <= original_price))),
    CONSTRAINT chk_bookings_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'IN_PROGRESS'::character varying, 'COMPLETED'::character varying, 'CANCELLED'::character varying])::text[]))),
    CONSTRAINT chk_bookings_time CHECK ((start_at < end_at))
);


--
-- TOC entry 223 (class 1259 OID 17194)
-- Name: branches; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.branches (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(120) NOT NULL,
    address character varying(500) NOT NULL,
    phone_number character varying(20),
    opening_time time without time zone NOT NULL,
    closing_time time without time zone NOT NULL,
    image_url character varying(2048),
    description character varying(1000),
    status character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_branches_address CHECK (((length(btrim((address)::text)) >= 5) AND (length(btrim((address)::text)) <= 500))),
    CONSTRAINT chk_branches_image_url CHECK (((image_url IS NULL) OR ((image_url)::text ~ '^https?://[^[:space:]]+$'::text))),
    CONSTRAINT chk_branches_name CHECK (((length(btrim((name)::text)) >= 2) AND (length(btrim((name)::text)) <= 120))),
    CONSTRAINT chk_branches_operating_hours CHECK ((opening_time < closing_time)),
    CONSTRAINT chk_branches_phone_number CHECK (((phone_number IS NULL) OR ((phone_number)::text ~ '^(0[0-9]{9,10}|[+]84[0-9]{9,10})$'::text))),
    CONSTRAINT chk_branches_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);


--
-- TOC entry 235 (class 1259 OID 17573)
-- Name: favorites; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.favorites (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    customer_id uuid NOT NULL,
    barber_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- TOC entry 236 (class 1259 OID 17597)
-- Name: notifications; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notifications (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    recipient_user_id uuid NOT NULL,
    type character varying(32) NOT NULL,
    title character varying(255) NOT NULL,
    message text NOT NULL,
    reference_type character varying(16) NOT NULL,
    reference_id uuid NOT NULL,
    status character varying(16) DEFAULT 'UNREAD'::character varying NOT NULL,
    read_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_notifications_reference_type CHECK (((reference_type)::text = ANY ((ARRAY['BOOKING'::character varying, 'RESCHEDULE'::character varying])::text[]))),
    CONSTRAINT chk_notifications_status CHECK (((status)::text = ANY ((ARRAY['UNREAD'::character varying, 'READ'::character varying])::text[]))),
    CONSTRAINT chk_notifications_type CHECK (((type)::text = ANY ((ARRAY['BOOKING_CREATED'::character varying, 'BOOKING_CONFIRMED'::character varying, 'BOOKING_CANCELLED'::character varying, 'BOOKING_COMPLETED'::character varying, 'RESCHEDULE_REQUESTED'::character varying, 'RESCHEDULE_ACCEPTED'::character varying, 'RESCHEDULE_REJECTED'::character varying])::text[]))),
    CONSTRAINT chk_notifications_type_reference CHECK (((((type)::text = ANY ((ARRAY['BOOKING_CREATED'::character varying, 'BOOKING_CONFIRMED'::character varying, 'BOOKING_CANCELLED'::character varying, 'BOOKING_COMPLETED'::character varying])::text[])) AND ((reference_type)::text = 'BOOKING'::text)) OR (((type)::text = ANY ((ARRAY['RESCHEDULE_REQUESTED'::character varying, 'RESCHEDULE_ACCEPTED'::character varying, 'RESCHEDULE_REJECTED'::character varying])::text[])) AND ((reference_type)::text = 'RESCHEDULE'::text))))
);


--
-- TOC entry 221 (class 1259 OID 17144)
-- Name: password_reset_requests; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.password_reset_requests (
    email character varying(255) NOT NULL,
    otp_hash character varying(255),
    expires_at timestamp with time zone NOT NULL,
    resend_available_at timestamp with time zone NOT NULL,
    failed_attempts smallint DEFAULT 0 NOT NULL,
    verified_at timestamp with time zone,
    reset_token_hash character(64),
    reset_token_expires_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_password_reset_expiry CHECK ((resend_available_at <= expires_at)),
    CONSTRAINT chk_password_reset_failed_attempts CHECK ((failed_attempts >= 0)),
    CONSTRAINT chk_password_reset_otp_hash CHECK (((otp_hash IS NULL) OR ((otp_hash)::text ~ '^[0-9a-f]{64}$'::text))),
    CONSTRAINT chk_password_reset_token_expiry CHECK ((((reset_token_hash IS NULL) AND (reset_token_expires_at IS NULL)) OR ((reset_token_hash IS NOT NULL) AND (reset_token_expires_at IS NOT NULL)))),
    CONSTRAINT chk_password_reset_token_hash CHECK (((reset_token_hash IS NULL) OR (reset_token_hash ~ '^[0-9a-f]{64}$'::text))),
    CONSTRAINT chk_password_reset_verified CHECK (((verified_at IS NULL) OR (otp_hash IS NULL)))
);


--
-- TOC entry 231 (class 1259 OID 17372)
-- Name: promotions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promotions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(100) NOT NULL,
    description character varying(1000),
    promotion_type character varying(24) NOT NULL,
    discount_percent smallint NOT NULL,
    start_date date,
    end_date date,
    status character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
    is_system boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_promotions_dates CHECK (((((promotion_type)::text = 'SEASONAL'::text) AND (start_date IS NOT NULL) AND (end_date IS NOT NULL) AND (start_date <= end_date)) OR (((promotion_type)::text = ANY ((ARRAY['BIRTHDAY_DAY'::character varying, 'BIRTH_MONTH'::character varying])::text[])) AND (start_date IS NULL) AND (end_date IS NULL)))),
    CONSTRAINT chk_promotions_discount CHECK (((discount_percent >= 1) AND (discount_percent <= 100))),
    CONSTRAINT chk_promotions_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[]))),
    CONSTRAINT chk_promotions_type CHECK (((promotion_type)::text = ANY ((ARRAY['BIRTHDAY_DAY'::character varying, 'BIRTH_MONTH'::character varying, 'SEASONAL'::character varying])::text[])))
);


--
-- TOC entry 222 (class 1259 OID 17171)
-- Name: refresh_sessions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.refresh_sessions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    token_hash character(64) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    revoked_at timestamp with time zone,
    CONSTRAINT chk_refresh_sessions_expiry CHECK ((expires_at > created_at)),
    CONSTRAINT chk_refresh_sessions_revoked_at CHECK (((revoked_at IS NULL) OR (revoked_at >= created_at))),
    CONSTRAINT chk_refresh_sessions_token_hash CHECK ((token_hash ~ '^[0-9a-f]{64}$'::text))
);


--
-- TOC entry 233 (class 1259 OID 17468)
-- Name: reschedule_requests; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reschedule_requests (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    booking_id uuid NOT NULL,
    barber_id uuid NOT NULL,
    customer_id uuid NOT NULL,
    original_start_at timestamp with time zone NOT NULL,
    original_end_at timestamp with time zone NOT NULL,
    proposed_start_at timestamp with time zone NOT NULL,
    proposed_end_at timestamp with time zone NOT NULL,
    reason text,
    status character varying(16) DEFAULT 'PENDING'::character varying NOT NULL,
    decided_at timestamp with time zone,
    decided_by_user_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_reschedule_requests_original_time CHECK ((original_start_at < original_end_at)),
    CONSTRAINT chk_reschedule_requests_proposed_time CHECK ((proposed_start_at < proposed_end_at)),
    CONSTRAINT chk_reschedule_requests_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'ACCEPTED'::character varying, 'REJECTED'::character varying, 'CANCELLED'::character varying])::text[])))
);


--
-- TOC entry 240 (class 1259 OID 17712)
-- Name: review_moderation_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.review_moderation_history (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    review_id uuid NOT NULL,
    old_status character varying(16) NOT NULL,
    new_status character varying(16) NOT NULL,
    reason text,
    moderated_by_user_id uuid NOT NULL,
    moderated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_review_moderation_history_status CHECK (((old_status)::text <> (new_status)::text))
);


--
-- TOC entry 234 (class 1259 OID 17517)
-- Name: reviews; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reviews (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    booking_id uuid NOT NULL,
    customer_id uuid NOT NULL,
    barber_id uuid NOT NULL,
    branch_id uuid NOT NULL,
    service_id uuid NOT NULL,
    rating smallint NOT NULL,
    comment character varying(1000),
    status character varying(16) DEFAULT 'VISIBLE'::character varying NOT NULL,
    moderation_reason text,
    moderated_at timestamp with time zone,
    moderated_by_user_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_reviews_rating CHECK (((rating >= 1) AND (rating <= 5))),
    CONSTRAINT chk_reviews_status CHECK (((status)::text = ANY ((ARRAY['VISIBLE'::character varying, 'HIDDEN'::character varying])::text[])))
);


--
-- TOC entry 237 (class 1259 OID 17629)
-- Name: salon_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.salon_settings (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    singleton_key smallint DEFAULT 1 NOT NULL,
    salon_name character varying(120) NOT NULL,
    description text,
    logo_url character varying(2048),
    website_url character varying(2048),
    hotline character varying(20),
    support_email character varying(255),
    facebook_url character varying(2048),
    instagram_url character varying(2048),
    booking_policy text,
    cancellation_policy text,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_by_user_id uuid,
    CONSTRAINT chk_salon_settings_singleton CHECK ((singleton_key = 1))
);


--
-- TOC entry 224 (class 1259 OID 17220)
-- Name: services; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.services (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(120) NOT NULL,
    description character varying(1000),
    duration_minutes integer NOT NULL,
    price bigint NOT NULL,
    image_url character varying(2048),
    status character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_services_duration CHECK (((duration_minutes >= 1) AND (duration_minutes <= 480))),
    CONSTRAINT chk_services_image_url CHECK (((image_url IS NULL) OR ((image_url)::text ~* '^https?://[^[:space:]]+$'::text))),
    CONSTRAINT chk_services_name CHECK (((length(btrim((name)::text)) >= 2) AND (length(btrim((name)::text)) <= 120))),
    CONSTRAINT chk_services_price CHECK (((price >= 0) AND (price <= 1000000000))),
    CONSTRAINT chk_services_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);


--
-- TOC entry 220 (class 1259 OID 17111)
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    full_name character varying(100) NOT NULL,
    email character varying(255) NOT NULL,
    phone_number character varying(20),
    birth_date date,
    address character varying(255),
    password_hash text NOT NULL,
    role character varying(16) NOT NULL,
    status character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
    token_version integer DEFAULT 0 NOT NULL,
    password_setup_required boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_users_email CHECK ((((email)::text = lower(btrim((email)::text))) AND ((email)::text ~ '^[^[:space:]@]+@[^[:space:]@]+[.][^[:space:]@]+$'::text))),
    CONSTRAINT chk_users_full_name CHECK (((length(btrim((full_name)::text)) >= 2) AND (length(btrim((full_name)::text)) <= 100))),
    CONSTRAINT chk_users_password_hash CHECK ((length(btrim(password_hash)) > 0)),
    CONSTRAINT chk_users_phone_number CHECK (((phone_number IS NULL) OR ((phone_number)::text ~ '^(0|[+]84)[35789][0-9]{8}$'::text))),
    CONSTRAINT chk_users_role CHECK (((role)::text = ANY ((ARRAY['CUSTOMER'::character varying, 'BARBER'::character varying, 'ADMIN'::character varying])::text[]))),
    CONSTRAINT chk_users_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[]))),
    CONSTRAINT chk_users_token_version CHECK ((token_version >= 0))
);


--
-- TOC entry 5438 (class 2606 OID 17751)
-- Name: audit_logs audit_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_logs
    ADD CONSTRAINT audit_logs_pkey PRIMARY KEY (id);


--
-- TOC entry 5432 (class 2606 OID 17689)
-- Name: barber_branch_history barber_branch_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_branch_history
    ADD CONSTRAINT barber_branch_history_pkey PRIMARY KEY (id);


--
-- TOC entry 5391 (class 2606 OID 17363)
-- Name: barber_time_off barber_time_off_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_time_off
    ADD CONSTRAINT barber_time_off_pkey PRIMARY KEY (id);


--
-- TOC entry 5381 (class 2606 OID 17308)
-- Name: barber_weekly_schedules barber_weekly_schedules_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_weekly_schedules
    ADD CONSTRAINT barber_weekly_schedules_pkey PRIMARY KEY (barber_id);


--
-- TOC entry 5383 (class 2606 OID 17323)
-- Name: barber_working_days barber_working_days_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_working_days
    ADD CONSTRAINT barber_working_days_pkey PRIMARY KEY (id);


--
-- TOC entry 5387 (class 2606 OID 17341)
-- Name: barber_working_shifts barber_working_shifts_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_working_shifts
    ADD CONSTRAINT barber_working_shifts_pkey PRIMARY KEY (id);


--
-- TOC entry 5373 (class 2606 OID 17265)
-- Name: barbers barbers_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barbers
    ADD CONSTRAINT barbers_pkey PRIMARY KEY (id);


--
-- TOC entry 5375 (class 2606 OID 17267)
-- Name: barbers barbers_user_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barbers
    ADD CONSTRAINT barbers_user_id_key UNIQUE (user_id);


--
-- TOC entry 5429 (class 2606 OID 17664)
-- Name: booking_status_history booking_status_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.booking_status_history
    ADD CONSTRAINT booking_status_history_pkey PRIMARY KEY (id);


--
-- TOC entry 5398 (class 2606 OID 17430)
-- Name: bookings bookings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT bookings_pkey PRIMARY KEY (id);


--
-- TOC entry 5366 (class 2606 OID 17218)
-- Name: branches branches_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.branches
    ADD CONSTRAINT branches_pkey PRIMARY KEY (id);


--
-- TOC entry 5393 (class 2606 OID 17365)
-- Name: barber_time_off ex_barber_time_off_overlap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_time_off
    ADD CONSTRAINT ex_barber_time_off_overlap EXCLUDE USING gist (barber_id WITH =, tstzrange(start_at, end_at, '[)'::text) WITH &&);


--
-- TOC entry 5389 (class 2606 OID 17760)
-- Name: barber_working_shifts ex_barber_working_shifts_overlap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_working_shifts
    ADD CONSTRAINT ex_barber_working_shifts_overlap EXCLUDE USING gist (working_day_id WITH =, numrange(EXTRACT(epoch FROM start_time), EXTRACT(epoch FROM end_time), '[)'::text) WITH &&);


--
-- TOC entry 5400 (class 2606 OID 17432)
-- Name: bookings ex_bookings_barber_time_overlap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT ex_bookings_barber_time_overlap EXCLUDE USING gist (barber_id WITH =, tstzrange(start_at, end_at, '[)'::text) WITH &&) WHERE (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'IN_PROGRESS'::character varying])::text[])));


--
-- TOC entry 5416 (class 2606 OID 17583)
-- Name: favorites favorites_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.favorites
    ADD CONSTRAINT favorites_pkey PRIMARY KEY (id);


--
-- TOC entry 5423 (class 2606 OID 17621)
-- Name: notifications notifications_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT notifications_pkey PRIMARY KEY (id);


--
-- TOC entry 5359 (class 2606 OID 17165)
-- Name: password_reset_requests password_reset_requests_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_requests
    ADD CONSTRAINT password_reset_requests_pkey PRIMARY KEY (email);


--
-- TOC entry 5379 (class 2606 OID 17287)
-- Name: barber_services pk_barber_services; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_services
    ADD CONSTRAINT pk_barber_services PRIMARY KEY (barber_id, service_id);


--
-- TOC entry 5396 (class 2606 OID 17395)
-- Name: promotions promotions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promotions
    ADD CONSTRAINT promotions_pkey PRIMARY KEY (id);


--
-- TOC entry 5362 (class 2606 OID 17185)
-- Name: refresh_sessions refresh_sessions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.refresh_sessions
    ADD CONSTRAINT refresh_sessions_pkey PRIMARY KEY (id);


--
-- TOC entry 5408 (class 2606 OID 17492)
-- Name: reschedule_requests reschedule_requests_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reschedule_requests
    ADD CONSTRAINT reschedule_requests_pkey PRIMARY KEY (id);


--
-- TOC entry 5436 (class 2606 OID 17727)
-- Name: review_moderation_history review_moderation_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.review_moderation_history
    ADD CONSTRAINT review_moderation_history_pkey PRIMARY KEY (id);


--
-- TOC entry 5412 (class 2606 OID 17541)
-- Name: reviews reviews_booking_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT reviews_booking_id_key UNIQUE (booking_id);


--
-- TOC entry 5414 (class 2606 OID 17539)
-- Name: reviews reviews_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT reviews_pkey PRIMARY KEY (id);


--
-- TOC entry 5425 (class 2606 OID 17643)
-- Name: salon_settings salon_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.salon_settings
    ADD CONSTRAINT salon_settings_pkey PRIMARY KEY (id);


--
-- TOC entry 5370 (class 2606 OID 17242)
-- Name: services services_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.services
    ADD CONSTRAINT services_pkey PRIMARY KEY (id);


--
-- TOC entry 5385 (class 2606 OID 17325)
-- Name: barber_working_days uq_barber_working_days; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_working_days
    ADD CONSTRAINT uq_barber_working_days UNIQUE (barber_id, day_of_week);


--
-- TOC entry 5419 (class 2606 OID 17585)
-- Name: favorites uq_favorites_customer_barber; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.favorites
    ADD CONSTRAINT uq_favorites_customer_barber UNIQUE (customer_id, barber_id);


--
-- TOC entry 5364 (class 2606 OID 17187)
-- Name: refresh_sessions uq_refresh_sessions_token_hash; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.refresh_sessions
    ADD CONSTRAINT uq_refresh_sessions_token_hash UNIQUE (token_hash);


--
-- TOC entry 5427 (class 2606 OID 17645)
-- Name: salon_settings uq_salon_settings_singleton; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.salon_settings
    ADD CONSTRAINT uq_salon_settings_singleton UNIQUE (singleton_key);


--
-- TOC entry 5354 (class 2606 OID 17143)
-- Name: users uq_users_email; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT uq_users_email UNIQUE (email);


--
-- TOC entry 5357 (class 2606 OID 17140)
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- TOC entry 5439 (class 1259 OID 17757)
-- Name: idx_audit_logs_actor_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_logs_actor_created ON public.audit_logs USING btree (actor_user_id, created_at DESC);


--
-- TOC entry 5440 (class 1259 OID 17758)
-- Name: idx_audit_logs_entity_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_logs_entity_created ON public.audit_logs USING btree (entity_type, entity_id, created_at DESC);


--
-- TOC entry 5433 (class 1259 OID 17710)
-- Name: idx_barber_branch_history_barber_changed; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_barber_branch_history_barber_changed ON public.barber_branch_history USING btree (barber_id, changed_at DESC);


--
-- TOC entry 5377 (class 1259 OID 17298)
-- Name: idx_barber_services_service_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_barber_services_service_id ON public.barber_services USING btree (service_id);


--
-- TOC entry 5394 (class 1259 OID 17371)
-- Name: idx_barber_time_off_barber_start; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_barber_time_off_barber_start ON public.barber_time_off USING btree (barber_id, start_at);


--
-- TOC entry 5376 (class 1259 OID 17278)
-- Name: idx_barbers_branch_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_barbers_branch_status ON public.barbers USING btree (branch_id, status);


--
-- TOC entry 5430 (class 1259 OID 17675)
-- Name: idx_booking_status_history_booking_changed; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_booking_status_history_booking_changed ON public.booking_status_history USING btree (booking_id, changed_at DESC);


--
-- TOC entry 5401 (class 1259 OID 17464)
-- Name: idx_bookings_barber_start; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bookings_barber_start ON public.bookings USING btree (barber_id, start_at);


--
-- TOC entry 5402 (class 1259 OID 17465)
-- Name: idx_bookings_branch_start; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bookings_branch_start ON public.bookings USING btree (branch_id, start_at);


--
-- TOC entry 5403 (class 1259 OID 17463)
-- Name: idx_bookings_customer_start; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bookings_customer_start ON public.bookings USING btree (customer_id, start_at DESC);


--
-- TOC entry 5404 (class 1259 OID 17466)
-- Name: idx_bookings_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_bookings_status ON public.bookings USING btree (status);


--
-- TOC entry 5367 (class 1259 OID 17219)
-- Name: idx_branches_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_branches_status ON public.branches USING btree (status);


--
-- TOC entry 5417 (class 1259 OID 17596)
-- Name: idx_favorites_barber; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_favorites_barber ON public.favorites USING btree (barber_id);


--
-- TOC entry 5420 (class 1259 OID 17627)
-- Name: idx_notifications_recipient_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_notifications_recipient_created ON public.notifications USING btree (recipient_user_id, created_at DESC);


--
-- TOC entry 5421 (class 1259 OID 17628)
-- Name: idx_notifications_recipient_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_notifications_recipient_status ON public.notifications USING btree (recipient_user_id, status);


--
-- TOC entry 5360 (class 1259 OID 17193)
-- Name: idx_refresh_sessions_user_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_refresh_sessions_user_expiry ON public.refresh_sessions USING btree (user_id, expires_at);


--
-- TOC entry 5405 (class 1259 OID 17515)
-- Name: idx_reschedule_requests_barber_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_reschedule_requests_barber_created ON public.reschedule_requests USING btree (barber_id, created_at DESC);


--
-- TOC entry 5406 (class 1259 OID 17514)
-- Name: idx_reschedule_requests_customer_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_reschedule_requests_customer_created ON public.reschedule_requests USING btree (customer_id, created_at DESC);


--
-- TOC entry 5434 (class 1259 OID 17738)
-- Name: idx_review_moderation_history_review_moderated; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_review_moderation_history_review_moderated ON public.review_moderation_history USING btree (review_id, moderated_at DESC);


--
-- TOC entry 5410 (class 1259 OID 17572)
-- Name: idx_reviews_barber_status_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_reviews_barber_status_created ON public.reviews USING btree (barber_id, status, created_at DESC);


--
-- TOC entry 5368 (class 1259 OID 17244)
-- Name: idx_services_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_services_status ON public.services USING btree (status);


--
-- TOC entry 5409 (class 1259 OID 17513)
-- Name: uq_reschedule_requests_pending_booking; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_reschedule_requests_pending_booking ON public.reschedule_requests USING btree (booking_id) WHERE ((status)::text = 'PENDING'::text);


--
-- TOC entry 5371 (class 1259 OID 17243)
-- Name: uq_services_name_lower; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_services_name_lower ON public.services USING btree (lower(btrim((name)::text)));


--
-- TOC entry 5355 (class 1259 OID 17141)
-- Name: uq_users_email_lower; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_users_email_lower ON public.users USING btree (lower((email)::text));


--
-- TOC entry 5479 (class 2606 OID 17752)
-- Name: audit_logs fk_audit_logs_actor_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_logs
    ADD CONSTRAINT fk_audit_logs_actor_user FOREIGN KEY (actor_user_id) REFERENCES public.users(id);


--
-- TOC entry 5473 (class 2606 OID 17690)
-- Name: barber_branch_history fk_barber_branch_history_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_branch_history
    ADD CONSTRAINT fk_barber_branch_history_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5474 (class 2606 OID 17700)
-- Name: barber_branch_history fk_barber_branch_history_new_branch; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_branch_history
    ADD CONSTRAINT fk_barber_branch_history_new_branch FOREIGN KEY (new_branch_id) REFERENCES public.branches(id);


--
-- TOC entry 5475 (class 2606 OID 17695)
-- Name: barber_branch_history fk_barber_branch_history_old_branch; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_branch_history
    ADD CONSTRAINT fk_barber_branch_history_old_branch FOREIGN KEY (old_branch_id) REFERENCES public.branches(id);


--
-- TOC entry 5476 (class 2606 OID 17705)
-- Name: barber_branch_history fk_barber_branch_history_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_branch_history
    ADD CONSTRAINT fk_barber_branch_history_user FOREIGN KEY (changed_by_user_id) REFERENCES public.users(id);


--
-- TOC entry 5445 (class 2606 OID 17288)
-- Name: barber_services fk_barber_services_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_services
    ADD CONSTRAINT fk_barber_services_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5446 (class 2606 OID 17293)
-- Name: barber_services fk_barber_services_service; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_services
    ADD CONSTRAINT fk_barber_services_service FOREIGN KEY (service_id) REFERENCES public.services(id);


--
-- TOC entry 5450 (class 2606 OID 17366)
-- Name: barber_time_off fk_barber_time_off_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_time_off
    ADD CONSTRAINT fk_barber_time_off_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5447 (class 2606 OID 17309)
-- Name: barber_weekly_schedules fk_barber_weekly_schedules_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_weekly_schedules
    ADD CONSTRAINT fk_barber_weekly_schedules_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5448 (class 2606 OID 17326)
-- Name: barber_working_days fk_barber_working_days_schedule; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_working_days
    ADD CONSTRAINT fk_barber_working_days_schedule FOREIGN KEY (barber_id) REFERENCES public.barber_weekly_schedules(barber_id) ON DELETE CASCADE;


--
-- TOC entry 5449 (class 2606 OID 17342)
-- Name: barber_working_shifts fk_barber_working_shifts_day; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barber_working_shifts
    ADD CONSTRAINT fk_barber_working_shifts_day FOREIGN KEY (working_day_id) REFERENCES public.barber_working_days(id) ON DELETE CASCADE;


--
-- TOC entry 5443 (class 2606 OID 17273)
-- Name: barbers fk_barbers_branch; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barbers
    ADD CONSTRAINT fk_barbers_branch FOREIGN KEY (branch_id) REFERENCES public.branches(id);


--
-- TOC entry 5444 (class 2606 OID 17268)
-- Name: barbers fk_barbers_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.barbers
    ADD CONSTRAINT fk_barbers_user FOREIGN KEY (user_id) REFERENCES public.users(id);


--
-- TOC entry 5471 (class 2606 OID 17665)
-- Name: booking_status_history fk_booking_status_history_booking; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.booking_status_history
    ADD CONSTRAINT fk_booking_status_history_booking FOREIGN KEY (booking_id) REFERENCES public.bookings(id);


--
-- TOC entry 5472 (class 2606 OID 17670)
-- Name: booking_status_history fk_booking_status_history_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.booking_status_history
    ADD CONSTRAINT fk_booking_status_history_user FOREIGN KEY (changed_by_user_id) REFERENCES public.users(id);


--
-- TOC entry 5451 (class 2606 OID 17438)
-- Name: bookings fk_bookings_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT fk_bookings_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5452 (class 2606 OID 17443)
-- Name: bookings fk_bookings_branch; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT fk_bookings_branch FOREIGN KEY (branch_id) REFERENCES public.branches(id);


--
-- TOC entry 5453 (class 2606 OID 17458)
-- Name: bookings fk_bookings_cancelled_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT fk_bookings_cancelled_user FOREIGN KEY (cancelled_by_user_id) REFERENCES public.users(id);


--
-- TOC entry 5454 (class 2606 OID 17433)
-- Name: bookings fk_bookings_customer; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT fk_bookings_customer FOREIGN KEY (customer_id) REFERENCES public.users(id);


--
-- TOC entry 5455 (class 2606 OID 17453)
-- Name: bookings fk_bookings_promotion; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT fk_bookings_promotion FOREIGN KEY (promotion_id) REFERENCES public.promotions(id);


--
-- TOC entry 5456 (class 2606 OID 17448)
-- Name: bookings fk_bookings_service; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.bookings
    ADD CONSTRAINT fk_bookings_service FOREIGN KEY (service_id) REFERENCES public.services(id);


--
-- TOC entry 5467 (class 2606 OID 17591)
-- Name: favorites fk_favorites_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.favorites
    ADD CONSTRAINT fk_favorites_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5468 (class 2606 OID 17586)
-- Name: favorites fk_favorites_customer; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.favorites
    ADD CONSTRAINT fk_favorites_customer FOREIGN KEY (customer_id) REFERENCES public.users(id);


--
-- TOC entry 5469 (class 2606 OID 17622)
-- Name: notifications fk_notifications_recipient; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_user_id) REFERENCES public.users(id);


--
-- TOC entry 5441 (class 2606 OID 17166)
-- Name: password_reset_requests fk_password_reset_requests_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_requests
    ADD CONSTRAINT fk_password_reset_requests_user FOREIGN KEY (email) REFERENCES public.users(email) ON UPDATE RESTRICT ON DELETE CASCADE;


--
-- TOC entry 5442 (class 2606 OID 17188)
-- Name: refresh_sessions fk_refresh_sessions_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.refresh_sessions
    ADD CONSTRAINT fk_refresh_sessions_user FOREIGN KEY (user_id) REFERENCES public.users(id) ON UPDATE RESTRICT ON DELETE CASCADE;


--
-- TOC entry 5457 (class 2606 OID 17498)
-- Name: reschedule_requests fk_reschedule_requests_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reschedule_requests
    ADD CONSTRAINT fk_reschedule_requests_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5458 (class 2606 OID 17493)
-- Name: reschedule_requests fk_reschedule_requests_booking; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reschedule_requests
    ADD CONSTRAINT fk_reschedule_requests_booking FOREIGN KEY (booking_id) REFERENCES public.bookings(id);


--
-- TOC entry 5459 (class 2606 OID 17503)
-- Name: reschedule_requests fk_reschedule_requests_customer; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reschedule_requests
    ADD CONSTRAINT fk_reschedule_requests_customer FOREIGN KEY (customer_id) REFERENCES public.users(id);


--
-- TOC entry 5460 (class 2606 OID 17508)
-- Name: reschedule_requests fk_reschedule_requests_decided_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reschedule_requests
    ADD CONSTRAINT fk_reschedule_requests_decided_user FOREIGN KEY (decided_by_user_id) REFERENCES public.users(id);


--
-- TOC entry 5477 (class 2606 OID 17728)
-- Name: review_moderation_history fk_review_moderation_history_review; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.review_moderation_history
    ADD CONSTRAINT fk_review_moderation_history_review FOREIGN KEY (review_id) REFERENCES public.reviews(id);


--
-- TOC entry 5478 (class 2606 OID 17733)
-- Name: review_moderation_history fk_review_moderation_history_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.review_moderation_history
    ADD CONSTRAINT fk_review_moderation_history_user FOREIGN KEY (moderated_by_user_id) REFERENCES public.users(id);


--
-- TOC entry 5461 (class 2606 OID 17552)
-- Name: reviews fk_reviews_barber; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fk_reviews_barber FOREIGN KEY (barber_id) REFERENCES public.barbers(id);


--
-- TOC entry 5462 (class 2606 OID 17542)
-- Name: reviews fk_reviews_booking; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fk_reviews_booking FOREIGN KEY (booking_id) REFERENCES public.bookings(id);


--
-- TOC entry 5463 (class 2606 OID 17557)
-- Name: reviews fk_reviews_branch; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fk_reviews_branch FOREIGN KEY (branch_id) REFERENCES public.branches(id);


--
-- TOC entry 5464 (class 2606 OID 17547)
-- Name: reviews fk_reviews_customer; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fk_reviews_customer FOREIGN KEY (customer_id) REFERENCES public.users(id);


--
-- TOC entry 5465 (class 2606 OID 17567)
-- Name: reviews fk_reviews_moderated_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fk_reviews_moderated_user FOREIGN KEY (moderated_by_user_id) REFERENCES public.users(id);


--
-- TOC entry 5466 (class 2606 OID 17562)
-- Name: reviews fk_reviews_service; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fk_reviews_service FOREIGN KEY (service_id) REFERENCES public.services(id);


--
-- TOC entry 5470 (class 2606 OID 17646)
-- Name: salon_settings fk_salon_settings_updated_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.salon_settings
    ADD CONSTRAINT fk_salon_settings_updated_user FOREIGN KEY (updated_by_user_id) REFERENCES public.users(id);


-- Completed on 2026-11-30 09:04:28

--
-- PostgreSQL database dump complete
--

\unrestrict 6ww4aEHIYVLV2ayrwZivXnFe3Cn2aY0c0OMnj9oXGrvCCXdhf0AGWsYsyGSEAdq

